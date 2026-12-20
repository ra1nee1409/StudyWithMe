package com.studywithme.controller.api;

import com.studywithme.dto.response.ApiResponse;
import com.studywithme.dto.user.CapNhatHoSoRequest;
import com.studywithme.dto.user.DoiMatKhauRequest;
import com.studywithme.entity.NguoiDung;
import com.studywithme.security.JwtTokenProvider;
import com.studywithme.security.UserPrincipal;
import com.studywithme.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/profile")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class ProfileApiController {

    private final ProfileService profileService;
    private final JwtTokenProvider jwtTokenProvider;

    /**
     * API Lấy thông tin cá nhân hiện tại
     */
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<Map<String, Object>>> layThongTinCaNhan(Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Vui lòng đăng nhập."));
        }

        NguoiDung user = profileService.layThongTinNguoiDung(principal.getName());
        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId());
        data.put("email", user.getEmail());
        data.put("hoTen", user.getHoTen());
        data.put("soDienThoai", user.getSoDienThoai());
        data.put("anhDaiDien", user.getAnhDaiDien());
        data.put("trangThai", user.getTrangThai());
        data.put("danhSachVaiTro", user.getDanhSachVaiTro());

        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin tài khoản thành công.", data));
    }

    /**
     * API Cập nhật thông tin cá nhân (Họ tên, SĐT, Avatar, Giới thiệu) - KHÔNG ĐỔI EMAIL
     */
    @PutMapping("/cap-nhat")
    public ResponseEntity<ApiResponse<String>> capNhatThongTin(
            @Valid @RequestBody CapNhatHoSoRequest request,
            Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Vui lòng đăng nhập."));
        }

        profileService.capNhatThongTin(principal.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật thông tin cá nhân thành công."));
    }

    /**
     * API Đổi mật khẩu
     */
    @PostMapping("/doi-mat-khau")
    public ResponseEntity<ApiResponse<String>> doiMatKhau(
            @Valid @RequestBody DoiMatKhauRequest request,
            Principal principal,
            HttpServletRequest httpRequest) {
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Vui lòng đăng nhập."));
        }

        profileService.doiMatKhau(principal.getName(), request);
        // Cấp lại JWT mới khớp dấu vân tay mật khẩu mới để phiên hiện tại không bị văng 401 (các token cũ trên thiết bị khác vẫn bị vô hiệu)
        NguoiDung updated = profileService.layThongTinNguoiDung(principal.getName());
        String freshToken = jwtTokenProvider.generateTokenFromUserPrincipal(UserPrincipal.create(updated));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, jwtTokenProvider.buildAuthCookie(freshToken, httpRequest.isSecure()).toString())
                .body(ApiResponse.success("Đổi mật khẩu thành công.", freshToken));
    }

    /**
     * API Tự xóa tài khoản cá nhân (yêu cầu xác thực mật khẩu hiện tại)
     */
    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<String>> xoaTaiKhoanCuaToi(
            @RequestBody(required = false) Map<String, String> body,
            Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Vui lòng đăng nhập."));
        }
        String matKhauHienTai = body != null ? body.get("matKhauHienTai") : null;
        profileService.xoaTaiKhoanCuaToi(principal.getName(), matKhauHienTai);
        return ResponseEntity.ok(ApiResponse.success("Đã xóa tài khoản thành công."));
    }
}

