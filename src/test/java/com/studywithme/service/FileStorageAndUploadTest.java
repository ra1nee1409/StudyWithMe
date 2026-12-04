package com.studywithme.service;

import com.studywithme.controller.api.UploadApiController;
import com.studywithme.dto.response.ApiResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageAndUploadTest {

    private static final byte[] VALID_JPEG = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    private static final byte[] VALID_PNG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
    private static final byte[] VALID_PDF = "%PDF-1.4\n%test".getBytes();

    @TempDir
    Path tempRoot;

    @Test
    @DisplayName("Khoi tao du 4 thu muc phan loai, luu dung thu muc va xoa duoc tep cu an toan")
    void storesFilesInDedicatedSubfoldersAndDeletesOldFile() {
        FileStorageService storage = new FileStorageService(tempRoot.toString());
        storage.initDirectories();

        assertTrue(Files.isDirectory(tempRoot.resolve("banners")));
        assertTrue(Files.isDirectory(tempRoot.resolve("cv")));
        assertTrue(Files.isDirectory(tempRoot.resolve("avatars")));
        assertTrue(Files.isDirectory(tempRoot.resolve("courses")));

        MockMultipartFile jpg = new MockMultipartFile("file", "pic.jpg", "image/jpeg", VALID_JPEG);
        MockMultipartFile pdf = new MockMultipartFile("file", "degree.pdf", "application/pdf", VALID_PDF);

        String bannerUrl = storage.luuAnh(jpg, FileStorageService.FOLDER_BANNERS);
        String avatarUrl = storage.luuAnh(jpg, FileStorageService.FOLDER_AVATARS);
        String courseUrl = storage.luuAnh(jpg, FileStorageService.FOLDER_COURSES);
        String cvUrl = storage.luuTepChungChi(pdf);

        assertTrue(bannerUrl.startsWith("/uploads/banners/"));
        assertTrue(avatarUrl.startsWith("/uploads/avatars/"));
        assertTrue(courseUrl.startsWith("/uploads/courses/"));
        assertTrue(cvUrl.startsWith("/uploads/cv/"));

        Path avatarPath = tempRoot.resolve(avatarUrl.replaceFirst("^/uploads/", ""));
        assertTrue(Files.exists(avatarPath));
        assertTrue(Files.exists(tempRoot.resolve(bannerUrl.replaceFirst("^/uploads/", ""))));
        assertTrue(Files.exists(tempRoot.resolve(courseUrl.replaceFirst("^/uploads/", ""))));
        assertTrue(Files.exists(tempRoot.resolve(cvUrl.replaceFirst("^/uploads/", ""))));

        // Xoa tep cu cuc bo thanh cong, bo qua URL ben ngoai va path traversal
        assertTrue(storage.xoaTepCu(avatarUrl));
        assertFalse(Files.exists(avatarPath));
        assertFalse(storage.xoaTepCu("https://example.com/a.jpg"));
        assertFalse(storage.xoaTepCu("/uploads/../../secret.txt"));
    }

    @Test
    @DisplayName("Chan thu muc la, duoi file doc hai, SVG va gia mao magic bytes")
    void rejectsInvalidFolderUnsafeExtensionsAndSpoofedMagicBytes() {
        FileStorageService storage = new FileStorageService(tempRoot.toString());
        MockMultipartFile jpg = new MockMultipartFile("file", "ok.jpg", "image/jpeg", VALID_JPEG);
        MockMultipartFile svg = new MockMultipartFile("file", "xss.svg", "image/svg+xml", "<svg/>".getBytes());
        MockMultipartFile exe = new MockMultipartFile("file", "bad.exe", "application/octet-stream", new byte[]{1});
        MockMultipartFile fakeJpg = new MockMultipartFile("file", "spoof.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes());
        MockMultipartFile fakePdf = new MockMultipartFile("file", "spoof.pdf", "application/pdf", "not a pdf".getBytes());

        assertThrows(IllegalArgumentException.class, () -> storage.luuAnh(jpg, "../etc"));
        assertThrows(IllegalArgumentException.class, () -> storage.luuAnh(svg, FileStorageService.FOLDER_AVATARS));
        assertThrows(IllegalArgumentException.class, () -> storage.luuAnh(exe, FileStorageService.FOLDER_COURSES));
        assertThrows(IllegalArgumentException.class, () -> storage.luuAnh(fakeJpg, FileStorageService.FOLDER_AVATARS));
        assertThrows(IllegalArgumentException.class, () -> storage.luuTepChungChi(exe));
        assertThrows(IllegalArgumentException.class, () -> storage.luuTepChungChi(fakePdf));
    }

    @Test
    @DisplayName("UploadApiController phan quyen dung theo tung loai thu muc")
    void enforcesRolePermissionsPerUploadType() {
        FileStorageService storage = new FileStorageService(tempRoot.toString());
        UploadApiController controller = new UploadApiController(storage, null);
        MockMultipartFile png = new MockMultipartFile("file", "thumb.png", "image/png", VALID_PNG);

        var studentAuth = new UsernamePasswordAuthenticationToken(
                "hv@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_HOC_VIEN")));
        var tutorAuth = new UsernamePasswordAuthenticationToken(
                "gv@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_GIANG_VIEN")));
        var adminAuth = new UsernamePasswordAuthenticationToken(
                "ad@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_QUAN_TRI")));

        // Hoc vien duoc tai avatar, bi chan courses & banners
        ResponseEntity<ApiResponse<Map<String, String>>> avatarRes = controller.uploadImage(png, "avatars", studentAuth);
        assertEquals(200, avatarRes.getStatusCode().value());
        assertTrue(avatarRes.getBody().getData().get("url").startsWith("/uploads/avatars/"));
        assertThrows(AccessDeniedException.class, () -> controller.uploadImage(png, "courses", studentAuth));
        assertThrows(AccessDeniedException.class, () -> controller.uploadImage(png, "banners", studentAuth));

        // Giang vien duoc tai courses, bi chan banners
        ResponseEntity<ApiResponse<Map<String, String>>> courseRes = controller.uploadImage(png, "courses", tutorAuth);
        assertTrue(courseRes.getBody().getData().get("url").startsWith("/uploads/courses/"));
        assertThrows(AccessDeniedException.class, () -> controller.uploadImage(png, "banners", tutorAuth));

        // Admin duoc tai banners
        ResponseEntity<ApiResponse<Map<String, String>>> bannerRes = controller.uploadImage(png, "banners", adminAuth);
        assertTrue(bannerRes.getBody().getData().get("url").startsWith("/uploads/banners/"));
    }
}
