package com.studywithme.controller.auth;

import com.studywithme.dto.request.DangKyRequest;
import com.studywithme.dto.request.DangNhapRequest;
import com.studywithme.dto.response.ApiResponse;
import com.studywithme.dto.response.JwtAuthResponse;
import com.studywithme.security.JwtTokenProvider;
import com.studywithme.security.UserPrincipal;
import com.studywithme.service.AuthService;
import com.studywithme.service.ForgotPasswordService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,63}$");

    private final AuthService authService;
    private final ForgotPasswordService forgotPasswordService;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(AuthService authService,
                          ForgotPasswordService forgotPasswordService,
                          JwtTokenProvider jwtTokenProvider) {
        this.authService = authService;
        this.forgotPasswordService = forgotPasswordService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/dang-nhap")
    public ResponseEntity<ApiResponse<JwtAuthResponse>> dangNhap(
            @Valid @RequestBody DangNhapRequest request,
            HttpServletRequest httpRequest) {
        JwtAuthResponse response = authService.dangNhap(request);
        ResponseCookie cookie = ResponseCookie.from("studywithme_token", response.getAccessToken())
                .httpOnly(true)
                .secure(httpRequest.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofDays(1))
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("Đăng nhập thành công", response));
    }

    @PostMapping("/dang-xuat")
    public ResponseEntity<ApiResponse<String>> dangXuat(HttpServletRequest httpRequest) {
        String token = extractToken(httpRequest);
        if (token != null) {
            jwtTokenProvider.revokeToken(token);
        }
        ResponseCookie clearCookie = ResponseCookie.from("studywithme_token", "")
                .httpOnly(true)
                .secure(httpRequest.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearCookie.toString())
                .body(ApiResponse.success("Đăng xuất thành công", null));
    }

    private static String extractToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (bearer != null && bearer.startsWith("Bearer ") && bearer.length() > 7) {
            return bearer.substring(7).trim();
        }
        if (request.getCookies() != null) {
            for (jakarta.servlet.http.Cookie c : request.getCookies()) {
                if (("studywithme_token".equals(c.getName()) || "token".equals(c.getName()))
                        && c.getValue() != null && !c.getValue().isBlank()) {
                    return c.getValue().trim();
                }
            }
        }
        return null;
    }

    @PostMapping("/dang-ky")
    public ResponseEntity<ApiResponse<String>> dangKy(@Valid @RequestBody DangKyRequest request) {
        String thongBao = authService.dangKy(request);
        return ResponseEntity.ok(ApiResponse.success(thongBao, null));
    }

    @GetMapping("/check-email")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkEmail(@RequestParam(required = false) String email) {
        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Email không được để trống"));
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (normalizedEmail.length() < 5 || normalizedEmail.length() > 50) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Email phải có độ dài từ 5 đến 50 ký tự"));
        }
        if (!EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Email không đúng định dạng chuẩn (ví dụ: user@example.com)"));
        }
        boolean exists = authService.kiemTraEmailTonTai(normalizedEmail);
        return ResponseEntity.ok(ApiResponse.success(
                exists ? "Email đã được sử dụng" : "Email khả dụng có thể sử dụng",
                Map.of("exists", exists, "available", !exists, "email", normalizedEmail)
        ));
    }

    @PostMapping("/quen-mat-khau")
    public ResponseEntity<ApiResponse<String>> quenMatKhau(@RequestBody Map<String, String> body) {
        String thongBao = forgotPasswordService.guiMaOtp(body != null ? body.get("email") : null);
        return ResponseEntity.ok(ApiResponse.success(thongBao, null));
    }

    @PostMapping("/dat-lai-mat-khau")
    public ResponseEntity<ApiResponse<String>> datLaiMatKhau(@RequestBody Map<String, String> body) {
        if (body == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Thiếu thông tin đặt lại mật khẩu."));
        }
        forgotPasswordService.datLaiMatKhau(
                body.get("email"),
                body.get("otp"),
                body.get("matKhauMoi"),
                body.get("xacNhanMatKhau"));
        return ResponseEntity.ok(ApiResponse.success("Đặt lại mật khẩu thành công! Vui lòng đăng nhập bằng mật khẩu mới.", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserPrincipal>> layThongTinHienTai(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Chưa đăng nhập"));
        }
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin người dùng thành công", userPrincipal));
    }
}
