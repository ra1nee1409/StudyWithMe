package com.studywithme.service;

import com.studywithme.entity.NguoiDung;
import com.studywithme.repository.NguoiDungRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

@Slf4j
@Service
public class ForgotPasswordService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,63}$");
    private static final long OTP_TTL_SECONDS = 15 * 60;
    private static final long RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_OTP_STORE_SIZE = 5000;

    private final NguoiDungRepository nguoiDungRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailUsername;
    private final String mailFrom;
    private final SecureRandom secureRandom = new SecureRandom();

    // shortcut: lưu OTP trong bộ nhớ tránh đổi schema DB, chuyển sang bảng DB hoặc Redis khi chạy nhiều instance
    private final Map<String, OtpEntry> otpStore = new ConcurrentHashMap<>();

    public ForgotPasswordService(
            NguoiDungRepository nguoiDungRepository,
            PasswordEncoder passwordEncoder,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${app.mail.from:}") String mailFrom) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSenderProvider = mailSenderProvider;
        this.mailUsername = mailUsername != null ? mailUsername.trim() : "";
        this.mailFrom = mailFrom != null ? mailFrom.trim() : "";
    }

    public boolean isSmtpConfigured() {
        return mailSenderProvider.getIfAvailable() != null && !mailUsername.isBlank();
    }

    public String guiMaOtp(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        if (!isSmtpConfigured()) {
            throw new IllegalStateException("Hệ thống chưa cấu hình SMTP Gmail (điền MAIL_USERNAME và MAIL_PASSWORD trong file .env).");
        }

        Instant now = Instant.now();
        if (otpStore.size() >= MAX_OTP_STORE_SIZE) {
            otpStore.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
            if (otpStore.size() >= MAX_OTP_STORE_SIZE) {
                throw new IllegalStateException("Hệ thống đang bận xử lý yêu cầu OTP. Vui lòng thử lại sau ít phút.");
            }
        }
        OtpEntry existing = otpStore.get(email);
        if (existing != null && now.isBefore(existing.createdAt.plusSeconds(RESEND_COOLDOWN_SECONDS))) {
            throw new IllegalArgumentException("Vui lòng đợi 60 giây trước khi yêu cầu gửi lại mã OTP.");
        }

        Optional<NguoiDung> userOpt = nguoiDungRepository.findByEmailIgnoreCase(email);
        if (userOpt.isPresent()) {
            String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
            otpStore.put(email, new OtpEntry(sha256Hex(otp), now, now.plusSeconds(OTP_TTL_SECONDS), new AtomicInteger(0)));
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                if (!mailFrom.isBlank()) {
                    msg.setFrom(mailFrom);
                }
                msg.setTo(email);
                msg.setSubject("[StudyWithMe] Mã OTP đặt lại mật khẩu");
                msg.setText("Xin chào " + userOpt.get().getHoTen() + ",\n\n"
                        + "Mã OTP đặt lại mật khẩu tài khoản StudyWithMe của bạn là: " + otp + "\n"
                        + "Mã có hiệu lực trong 15 phút và chỉ dùng một lần.\n\n"
                        + "Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này.");
                mailSenderProvider.getObject().send(msg);
            } catch (Exception e) {
                otpStore.remove(email);
                log.error("Không thể gửi email OTP đặt lại mật khẩu tới {}", email, e);
                throw new IllegalStateException("Không thể gửi email qua SMTP Gmail. Vui lòng kiểm tra MAIL_USERNAME / MAIL_PASSWORD (App Password).");
            }
        } else {
            // Tránh dò email tồn tại nhưng vẫn giới hạn tần suất gửi
            otpStore.put(email, new OtpEntry("", now, now.plusSeconds(RESEND_COOLDOWN_SECONDS), new AtomicInteger(MAX_ATTEMPTS)));
        }

        return "Nếu email tồn tại trên hệ thống, mã OTP 6 số đã được gửi tới hộp thư của bạn (hiệu lực 15 phút).";
    }

    @Transactional
    public void datLaiMatKhau(String rawEmail, String rawOtp, String matKhauMoi, String xacNhanMatKhau) {
        String email = normalizeEmail(rawEmail);
        String otp = rawOtp != null ? rawOtp.trim() : "";
        if (!otp.matches("^[0-9]{6}$")) {
            throw new IllegalArgumentException("Mã OTP phải gồm đúng 6 chữ số.");
        }
        String newPass = matKhauMoi != null ? matKhauMoi : "";
        if (newPass.length() < 6 || newPass.length() > 32) {
            throw new IllegalArgumentException("Mật khẩu mới phải từ 6 đến 32 ký tự.");
        }
        if (xacNhanMatKhau != null && !newPass.equals(xacNhanMatKhau)) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }

        OtpEntry entry = otpStore.get(email);
        if (entry == null || entry.otpHash.isEmpty()) {
            throw new IllegalArgumentException("Mã OTP không hợp lệ hoặc đã hết hạn.");
        }
        if (Instant.now().isAfter(entry.expiresAt)) {
            otpStore.remove(email);
            throw new IllegalArgumentException("Mã OTP đã hết hạn. Vui lòng yêu cầu mã mới.");
        }
        if (entry.attempts.incrementAndGet() > MAX_ATTEMPTS) {
            otpStore.remove(email);
            throw new IllegalArgumentException("Bạn đã nhập sai OTP quá 5 lần. Vui lòng yêu cầu mã mới.");
        }
        String providedHash = sha256Hex(otp);
        if (!MessageDigest.isEqual(
                entry.otpHash.getBytes(StandardCharsets.UTF_8),
                providedHash.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Mã OTP không chính xác.");
        }

        NguoiDung user = nguoiDungRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        user.setMatKhau(passwordEncoder.encode(newPass));
        nguoiDungRepository.save(user);
        otpStore.remove(email);
    }

    private static String normalizeEmail(String rawEmail) {
        String email = rawEmail != null ? rawEmail.trim().toLowerCase() : "";
        if (email.length() < 5 || email.length() > 50 || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Email không đúng định dạng chuẩn (5 - 50 ký tự).");
        }
        return email;
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Không thể băm mã OTP", e);
        }
    }

    private record OtpEntry(String otpHash, Instant createdAt, Instant expiresAt, AtomicInteger attempts) {
    }
}
