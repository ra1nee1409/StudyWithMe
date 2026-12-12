package com.studywithme.controller.api;

import com.studywithme.dto.cart.CheckoutRequest;
import com.studywithme.dto.cart.PaymentResultDto;
import com.studywithme.dto.response.ApiResponse;
import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.DonHang;
import com.studywithme.entity.NguoiDung;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.DonHangRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.service.PayOsService;
import com.studywithme.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
@Slf4j
public class PaymentApiController {

    private final PaymentService paymentService;
    private final PayOsService payOsService;
    private final NguoiDungRepository nguoiDungRepository;
    private final DonHangRepository donHangRepository;
    private final DatLich1k1Repository datLich1k1Repository;

    @Value("${app.payment.demo-enabled:false}")
    private boolean demoPaymentEnabled;

    private boolean isAdmin(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_QUAN_TRI".equals(a.getAuthority()));
    }

    /**
     * API Tạo đơn hàng và sinh link thanh toán VietQR payOS
     */
    @PostMapping("/tao-don-hang")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, String>>> taoDonHang(
            @Valid @RequestBody CheckoutRequest request,
            Principal principal,
            HttpServletRequest httpServletRequest) {

        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Vui lòng đăng nhập để thanh toán đơn hàng."));
        }

        NguoiDung user = nguoiDungRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin tài khoản người dùng."));

        String baseUrl = getBaseUrl(httpServletRequest);
        Map<String, String> paymentData = paymentService.taoDonHangVaLayUrlPayOs(request, user, baseUrl);

        return ResponseEntity.ok(ApiResponse.success("Khởi tạo đơn hàng thanh toán VietQR payOS thành công.", paymentData));
    }

    /**
     * Alias endpoint: POST /api/payment/payos/tao-don-hang
     */
    @PostMapping("/payos/tao-don-hang")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, String>>> taoDonHangPayOs(
            @Valid @RequestBody CheckoutRequest request,
            Principal principal,
            HttpServletRequest httpServletRequest) {
        return taoDonHang(request, principal, httpServletRequest);
    }

    /**
     * Endpoint Webhook chính thức nhận thông báo chuyển khoản thành công từ payOS
     * Hỗ trợ tự động xác thực URL khi bấm nút 'Xác nhận Webhook' trên Dashboard my.payos.vn
     * Tài liệu chuẩn: https://payos.vn/docs/du-lieu-tra-ve/webhook/
     */
    @PostMapping("/payos_transfer_handler")
    public ResponseEntity<Map<String, Object>> handlePayOSWebhook(@RequestBody Webhook webhookPayload) {
        try {
            log.info("Nhận Webhook từ payOS: code={}, desc={}, success={}",
                    webhookPayload.getCode(), webhookPayload.getDesc(), webhookPayload.getSuccess());

            // 1. Xác thực tính toàn vẹn và chữ ký số HMAC-SHA256 với checksumKey
            WebhookData data = payOsService.xacThucWebhook(webhookPayload);

            if (Boolean.FALSE.equals(webhookPayload.getSuccess())) {
                log.warn("Webhook PayOS báo giao dịch không thành công: code={}, desc={}", webhookPayload.getCode(), webhookPayload.getDesc());
                return ResponseEntity.ok(Map.of("success", true, "message", "Ignored unsuccessful payment event"));
            }

            if (data != null) {
                log.info("Dữ liệu giao dịch payOS: orderCode={}, amount={}, reference={}",
                        data.getOrderCode(), data.getAmount(), data.getReference());

                // 2. Xử lý kích hoạt đơn hàng & cộng tiền giảng viên
                boolean xuLyOk = payOsService.xuLyDonHangThanhCong(data);
                if (xuLyOk) {
                    return ResponseEntity.ok(Map.of(
                            "success", true,
                            "message", "Xử lý đơn hàng và kích hoạt khóa học thành công"
                    ));
                } else {
                    // Dữ liệu hợp lệ nhưng là bản tin test xác nhận webhook từ Dashboard my.payos.vn
                    log.info("Bản tin Webhook test từ payOS Dashboard đã được xác thực chữ ký hợp lệ.");
                    return ResponseEntity.ok(Map.of(
                            "success", true,
                            "message", "Webhook URL verified successfully"
                    ));
                }
            }

            return ResponseEntity.ok(Map.of("success", true, "message", "Webhook received"));
        } catch (Exception e) {
            log.error("Cảnh báo: Lỗi chữ ký hoặc dữ liệu webhook payOS không hợp lệ: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "Invalid webhook signature: " + e.getMessage()
            ));
        }
    }

    /**
     * API kiểm tra trạng thái đơn hàng payOS theo orderCode
     */
    @GetMapping("/kiem-tra/{orderCode}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentResultDto>> kiemTraDonHang(
            @PathVariable Long orderCode,
            Principal principal,
            Authentication authentication) {
        DonHang donHang = donHangRepository.findByOrderCodePayos(orderCode).orElse(null);
        if (donHang != null && !isAdmin(authentication)) {
            String ownerEmail = donHang.getNguoiDung() != null ? donHang.getNguoiDung().getEmail() : null;
            if (principal == null || ownerEmail == null || !ownerEmail.equalsIgnoreCase(principal.getName())) {
                throw new AccessDeniedException("Bạn không có quyền kiểm tra đơn hàng này.");
            }
        } else if (donHang == null && !isAdmin(authentication)) {
            DatLich1k1 caHoc = datLich1k1Repository.findByOrderCodePayos(orderCode).orElse(null);
            if (caHoc != null) {
                String studentEmail = caHoc.getHocVien() != null ? caHoc.getHocVien().getEmail() : null;
                String tutorEmail = caHoc.getGiangVien() != null && caHoc.getGiangVien().getNguoiDung() != null
                        ? caHoc.getGiangVien().getNguoiDung().getEmail() : null;
                String caller = principal != null ? principal.getName() : null;
                if (caller == null || (!caller.equalsIgnoreCase(studentEmail) && !caller.equalsIgnoreCase(tutorEmail))) {
                    throw new AccessDeniedException("Bạn không có quyền kiểm tra ca học này.");
                }
            }
        }
        PaymentResultDto result = paymentService.xuLyPayOsCallback(orderCode);
        if (result.isThanhCong()) {
            return ResponseEntity.ok(ApiResponse.success("Thanh toán thành công.", result));
        } else {
            return ResponseEntity.badRequest().body(ApiResponse.error(result.getThongDiep(), result));
        }
    }

    /**
     * API Tự động đăng ký Webhook URL với payOS qua SDK (Chỉ Quản trị viên hệ thống có quyền)
     */
    @PostMapping("/dang-ky-webhook")
    @PreAuthorize("hasAuthority('ROLE_QUAN_TRI')")
    public ResponseEntity<ApiResponse<String>> dangKyWebhook(@RequestParam String webhookUrl) {
        try {
            String registeredUrl = payOsService.dangKyWebhook(webhookUrl);
            return ResponseEntity.ok(ApiResponse.success("Đăng ký Webhook URL với payOS thành công.", registeredUrl));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Không thể đăng ký Webhook: " + e.getMessage()));
        }
    }

    /**
     * API Mô phỏng thanh toán thành công (chỉ bật khi app.payment.demo-enabled=true và yêu cầu đăng nhập)
     */
    @PostMapping("/demo/kich-hoat/{orderCode}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentResultDto>> demoKichHoatDonHang(
            @PathVariable Long orderCode,
            Principal principal,
            Authentication authentication) {
        if (!demoPaymentEnabled) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Chế độ thanh toán mô phỏng đang bị tắt trên môi trường này."));
        }
        DonHang donHang = donHangRepository.findByOrderCodePayos(orderCode).orElse(null);
        if (donHang != null) {
            if (!isAdmin(authentication)) {
                String ownerEmail = donHang.getNguoiDung() != null ? donHang.getNguoiDung().getEmail() : null;
                if (principal == null || ownerEmail == null || !ownerEmail.equalsIgnoreCase(principal.getName())) {
                    throw new AccessDeniedException("Bạn không có quyền kích hoạt đơn hàng này.");
                }
            }
            long amountVal = donHang.getTongTienThanhToan() != null ? donHang.getTongTienThanhToan().longValue() : 0L;
            payOsService.kichHoatDonHang(orderCode, "DEMO_TXN_" + System.currentTimeMillis(), amountVal);
            PaymentResultDto result = paymentService.xuLyPayOsCallback(orderCode);
            return ResponseEntity.ok(ApiResponse.success("Mô phỏng thanh toán VietQR payOS thành công.", result));
        }

        DatLich1k1 caHoc = datLich1k1Repository.findByOrderCodePayos(orderCode)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng hoặc ca học với mã orderCode: " + orderCode));

        if (!isAdmin(authentication)) {
            String ownerEmail = caHoc.getHocVien() != null ? caHoc.getHocVien().getEmail() : null;
            if (principal == null || ownerEmail == null || !ownerEmail.equalsIgnoreCase(principal.getName())) {
                throw new AccessDeniedException("Bạn không có quyền kích hoạt ký quỹ ca học này.");
            }
        }
        long amountVal = caHoc.getHocPhiCaHoc() != null ? caHoc.getHocPhiCaHoc().longValue() : 0L;
        payOsService.kichHoatDonHang(orderCode, "DEMO_1K1_" + System.currentTimeMillis(), amountVal);
        PaymentResultDto result = PaymentResultDto.builder()
                .thanhCong(true)
                .maDonHang(caHoc.getMaDatLich())
                .soTien(caHoc.getHocPhiCaHoc())
                .thongDiep("Mô phỏng ký quỹ ca học kèm 1-1 thành công.")
                .build();
        return ResponseEntity.ok(ApiResponse.success("Mô phỏng ký quỹ ca học kèm 1-1 thành công.", result));
    }

    private String getBaseUrl(HttpServletRequest request) {
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int serverPort = request.getServerPort();
        if ((scheme.equals("http") && serverPort == 80) || (scheme.equals("https") && serverPort == 443)) {
            return scheme + "://" + serverName;
        }
        return scheme + "://" + serverName + ":" + serverPort;
    }
}
