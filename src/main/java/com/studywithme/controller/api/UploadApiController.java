package com.studywithme.controller.api;

import com.studywithme.dto.response.ApiResponse;
import com.studywithme.repository.ChungChiGiangVienRepository;
import com.studywithme.security.UserPrincipal;
import com.studywithme.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

@RestController
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class UploadApiController {

    private final FileStorageService fileStorageService;
    private final ChungChiGiangVienRepository chungChiGiangVienRepository;

    @PostMapping(value = "/api/uploads/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam("type") String type,
            Authentication authentication) {
        String folder = type != null ? type.trim().toLowerCase(Locale.ROOT) : "";
        kiemTraQuyenTheoLoai(folder, authentication);

        String url = fileStorageService.luuAnh(file, folder);
        return ResponseEntity.ok(ApiResponse.success(
                "Tải ảnh lên thành công.",
                Map.of("url", url, "folder", folder)
        ));
    }

    @GetMapping("/uploads/cv/{filename:.+}")
    public ResponseEntity<Resource> getCvFile(
            @PathVariable("filename") String filename,
            Authentication authentication) throws Exception {
        if (filename == null || filename.isBlank() || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return ResponseEntity.badRequest().build();
        }
        boolean isAdmin = hasRole(authentication, "ROLE_QUAN_TRI");
        if (!isAdmin) {
            Long currentUserId = (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up)
                    ? up.getId() : null;
            String expectedUrl = "/uploads/cv/" + filename;
            if (currentUserId == null || !chungChiGiangVienRepository
                    .existsByGiangVienNguoiDungIdAndLinkAnhChungChi(currentUserId, expectedUrl)) {
                throw new AccessDeniedException("Bạn không có quyền xem tệp chứng chỉ này.");
            }
        }
        Path cvDir = fileStorageService.getRootDir().resolve(FileStorageService.FOLDER_CV).normalize();
        Path target = cvDir.resolve(filename).normalize();
        if (!target.startsWith(cvDir) || !Files.exists(target) || !Files.isRegularFile(target)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new UrlResource(target.toUri());
        MediaType mediaType = MediaTypeFactory.getMediaType(resource).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(mediaType)
                .body(resource);
    }

    private void kiemTraQuyenTheoLoai(String folder, Authentication authentication) {
        boolean isAdmin = hasRole(authentication, "ROLE_QUAN_TRI");
        boolean isTutor = hasRole(authentication, "ROLE_GIANG_VIEN");

        switch (folder) {
            case FileStorageService.FOLDER_AVATARS -> {
                // Mọi người dùng đã đăng nhập đều được tải ảnh đại diện của mình
            }
            case FileStorageService.FOLDER_COURSES -> {
                if (!isTutor && !isAdmin) {
                    throw new AccessDeniedException("Chỉ giảng viên hoặc quản trị viên mới được tải ảnh khóa học.");
                }
            }
            case FileStorageService.FOLDER_BANNERS -> {
                if (!isAdmin) {
                    throw new AccessDeniedException("Chỉ quản trị viên mới được tải ảnh banner.");
                }
            }
            default -> throw new IllegalArgumentException("Loại ảnh không hợp lệ. Chỉ hỗ trợ: avatars, courses, banners.");
        }
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> role.equals(a.getAuthority()));
    }
}
