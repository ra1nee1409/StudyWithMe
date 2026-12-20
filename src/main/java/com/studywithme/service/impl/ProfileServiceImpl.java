package com.studywithme.service.impl;

import com.studywithme.dto.user.CapNhatHoSoRequest;
import com.studywithme.dto.user.DoiMatKhauRequest;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.admin.TrangThaiRutTien;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.GhiDanhKhoaHocRepository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.repository.YeuCauRutTienRepository;
import com.studywithme.service.AdminNguoiDungService;
import com.studywithme.service.FileStorageService;
import com.studywithme.service.ProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileServiceImpl implements ProfileService {

    private final NguoiDungRepository nguoiDungRepository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final DatLich1k1Repository datLich1k1Repository;
    private final GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository;
    private final DangKyLopHocRepository dangKyLopHocRepository;
    private final YeuCauRutTienRepository yeuCauRutTienRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final AdminNguoiDungService adminNguoiDungService;

    @Override
    @Transactional(readOnly = true)
    public NguoiDung layThongTinNguoiDung(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email xác thực không hợp lệ.");
        }
        return nguoiDungRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin tài khoản với email: " + email));
    }

    @Override
    @Transactional
    public NguoiDung capNhatThongTin(String email, CapNhatHoSoRequest request) {
        NguoiDung user = layThongTinNguoiDung(email);

        // 1. Cập nhật thông tin cơ bản của Người Dùng (Tuyệt đối không đổi email)
        if (request.getHoTen() != null && !request.getHoTen().isBlank()) {
            String hoTen = request.getHoTen().trim();
            if (hoTen.length() < 2 || hoTen.length() > 50) {
                throw new IllegalArgumentException("Họ và tên phải từ 2 đến 50 ký tự.");
            }
            user.setHoTen(hoTen);
        }
        if (request.getSoDienThoai() != null) {
            String sdt = request.getSoDienThoai().trim();
            if (!sdt.isEmpty() && !sdt.matches("^[0-9]{10,11}$")) {
                throw new IllegalArgumentException("Số điện thoại phải gồm 10 đến 11 chữ số.");
            }
            user.setSoDienThoai(sdt.isEmpty() ? null : sdt);
        }
        String avatarCu = user.getAnhDaiDien();
        if (request.getAnhDaiDien() != null) {
            String avatar = request.getAnhDaiDien().trim();
            if (avatar.isEmpty()) {
                user.setAnhDaiDien(null);
            } else {
                boolean isExternal = avatar.matches("^https?://.+");
                boolean isAllowedLocal = avatar.startsWith("/uploads/avatars/") || avatar.startsWith("/images/");
                if ((!isExternal && !isAllowedLocal) || avatar.contains("..")) {
                    throw new IllegalArgumentException("Đường dẫn ảnh đại diện không hợp lệ.");
                }
                if (avatar.startsWith("/uploads/avatars/")
                        && nguoiDungRepository.existsByAnhDaiDienAndIdNot(avatar, user.getId())) {
                    throw new IllegalArgumentException("Đường dẫn ảnh đại diện nội bộ đang thuộc về tài khoản khác.");
                }
                user.setAnhDaiDien(avatar);
            }
        }
        user = nguoiDungRepository.save(user);
        if (avatarCu != null && !avatarCu.equals(user.getAnhDaiDien())
                && !nguoiDungRepository.existsByAnhDaiDien(avatarCu)) {
            fileStorageService.xoaTepCuTrongThuMuc(avatarCu, FileStorageService.FOLDER_AVATARS);
        }

        // 2. Nếu là Giảng viên / Gia sư, đồng thời cập nhật Hồ sơ giảng dạy
        hoSoGiangVienRepository.findByNguoiDungId(user.getId()).ifPresent(gv -> {
            if (request.getTieuDeChuyenMon() != null) {
                gv.setTieuDeChuyenMon(request.getTieuDeChuyenMon().trim());
            }
            if (request.getGioiThieuBanThan() != null) {
                gv.setGioiThieuBanThan(request.getGioiThieuBanThan().trim());
            }
            hoSoGiangVienRepository.save(gv);
        });

        log.info("Cập nhật thông tin cá nhân thành công cho tài khoản: {}", email);
        return user;
    }

    @Override
    @Transactional
    public void doiMatKhau(String email, DoiMatKhauRequest request) {
        if (request == null || request.getMatKhauHienTai() == null || request.getMatKhauHienTai().isBlank()
                || request.getMatKhauMoi() == null || request.getMatKhauMoi().isBlank()
                || request.getXacNhanMatKhau() == null || request.getXacNhanMatKhau().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ mật khẩu hiện tại, mật khẩu mới và xác nhận mật khẩu.");
        }
        if (request.getMatKhauMoi().length() < 6 || request.getMatKhauMoi().length() > 32) {
            throw new IllegalArgumentException("Mật khẩu mới phải từ 6 đến 32 ký tự.");
        }

        NguoiDung user = layThongTinNguoiDung(email);

        // 1. Xác thực mật khẩu cũ
        if (!passwordEncoder.matches(request.getMatKhauHienTai(), user.getMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không chính xác.");
        }

        // 2. Kiểm tra mật khẩu mới
        if (!request.getMatKhauMoi().equals(request.getXacNhanMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu mới và xác nhận mật khẩu không trùng khớp.");
        }

        if (passwordEncoder.matches(request.getMatKhauMoi(), user.getMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu mới không được trùng với mật khẩu hiện tại.");
        }

        // 3. Mã hóa và lưu mật khẩu mới
        user.setMatKhau(passwordEncoder.encode(request.getMatKhauMoi()));
        nguoiDungRepository.save(user);
        log.info("Đổi mật khẩu thành công cho tài khoản: {}", email);
    }

    @Override
    @Transactional
    public void xoaTaiKhoanCuaToi(String email, String matKhauHienTai) {
        if (matKhauHienTai == null || matKhauHienTai.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập mật khẩu hiện tại để xác nhận xóa tài khoản.");
        }
        NguoiDung user = layThongTinNguoiDung(email);
        if (!passwordEncoder.matches(matKhauHienTai, user.getMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không chính xác.");
        }
        kiemTraDieuKienTuXoaTaiKhoan(user);
        adminNguoiDungService.xoaNguoiDungVinhVien(user.getId(), null);
        log.info("Người dùng {} (ID #{}) đã tự xóa tài khoản thành công.", email, user.getId());
    }

    private void kiemTraDieuKienTuXoaTaiKhoan(NguoiDung user) {
        if (user.getSoDuVi() != null && user.getSoDuVi().compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalStateException("Không thể tự xóa tài khoản khi ví vẫn còn số dư. Vui lòng xử lý hết số dư trước.");
        }
        List<TrangThaiDatLich> activeEscrowStates = List.of(
                TrangThaiDatLich.DA_THANH_TOAN_KY_QUY, TrangThaiDatLich.DANG_DIEN_RA);
        if (datLich1k1Repository.existsByHocVienIdAndTrangThaiIn(user.getId(), activeEscrowStates)) {
            throw new IllegalStateException("Không thể tự xóa tài khoản khi vẫn còn ca học 1-1 đã ký quỹ hoặc đang diễn ra.");
        }
        hoSoGiangVienRepository.findByNguoiDungId(user.getId()).ifPresent(gv -> {
            if (gv.getSoDuVi() != null && gv.getSoDuVi().compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalStateException("Không thể tự xóa tài khoản giảng viên khi ví thu nhập vẫn còn số dư.");
            }
            if (yeuCauRutTienRepository.existsByGiangVienIdAndTrangThai(gv.getId(), TrangThaiRutTien.CHO_XU_LY)) {
                throw new IllegalStateException("Không thể tự xóa tài khoản khi vẫn còn yêu cầu rút tiền đang chờ xử lý.");
            }
            if (datLich1k1Repository.existsByGiangVienIdAndTrangThaiIn(gv.getId(), activeEscrowStates)) {
                throw new IllegalStateException("Không thể tự xóa tài khoản giảng viên khi vẫn còn ca học 1-1 đã ký quỹ với học viên.");
            }
            if (ghiDanhKhoaHocRepository.existsByKhoaHocGiangVienId(gv.getId())
                    || dangKyLopHocRepository.countByLopHocGiangVienId(gv.getId()) > 0) {
                throw new IllegalStateException("Không thể tự xóa tài khoản giảng viên đang có học viên ghi danh khóa học hoặc lớp trực tuyến. Vui lòng liên hệ quản trị viên.");
            }
        });
    }
}

