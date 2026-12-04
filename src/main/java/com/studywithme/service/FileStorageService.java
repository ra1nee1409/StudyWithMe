package com.studywithme.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    public static final String FOLDER_BANNERS = "banners";
    public static final String FOLDER_CV = "cv";
    public static final String FOLDER_AVATARS = "avatars";
    public static final String FOLDER_COURSES = "courses";

    private static final String PUBLIC_PREFIX = "/uploads/";
    private static final Set<String> IMAGE_FOLDERS = Set.of(FOLDER_BANNERS, FOLDER_AVATARS, FOLDER_COURSES);
    private static final Set<String> ALLOWED_IMAGE_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");
    private static final Set<String> ALLOWED_CV_EXTENSIONS = Set.of(".pdf", ".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> ALLOWED_CV_MIME_TYPES = Set.of(
            "application/pdf", "image/jpeg", "image/jpg", "image/png", "image/webp"
    );
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final long MAX_CV_BYTES = 10L * 1024 * 1024;

    private final Path rootDir;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.rootDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void initDirectories() {
        for (String sub : new String[]{FOLDER_BANNERS, FOLDER_CV, FOLDER_AVATARS, FOLDER_COURSES}) {
            try {
                Files.createDirectories(rootDir.resolve(sub));
            } catch (IOException ex) {
                throw new RuntimeException("Không thể khởi tạo thư mục lưu trữ: " + sub, ex);
            }
        }
    }

    public Path getRootDir() {
        return rootDir;
    }

    public String luuAnh(MultipartFile file, String subFolder) {
        if (subFolder == null || !IMAGE_FOLDERS.contains(subFolder)) {
            throw new IllegalArgumentException("Loại thư mục ảnh không hợp lệ: " + subFolder);
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn tệp ảnh để tải lên.");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Ảnh tải lên vượt quá dung lượng tối đa 10MB.");
        }

        String ext = extractExtension(file.getOriginalFilename());
        if (!ALLOWED_IMAGE_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Chỉ chấp nhận tệp ảnh định dạng JPG, JPEG, PNG, WEBP hoặc GIF.");
        }

        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()
                && (!contentType.toLowerCase(Locale.ROOT).startsWith("image/")
                || contentType.toLowerCase(Locale.ROOT).contains("svg"))) {
            throw new IllegalArgumentException("Định dạng nội dung tệp ảnh không hợp lệ.");
        }

        kiemTraMagicBytes(file, ext);
        return saveToFolder(file, subFolder, ext);
    }

    public String luuTepChungChi(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn tệp bằng cấp / chứng chỉ để tải lên.");
        }
        if (file.getSize() > MAX_CV_BYTES) {
            throw new IllegalArgumentException("Tệp bằng cấp / CV vượt quá dung lượng tối đa 10MB.");
        }

        String ext = extractExtension(file.getOriginalFilename());
        if (!ALLOWED_CV_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Chỉ chấp nhận tệp bằng cấp định dạng PDF, JPG, JPEG, PNG hoặc WEBP.");
        }

        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()
                && !ALLOWED_CV_MIME_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Định dạng nội dung tệp tải lên không hợp lệ.");
        }

        kiemTraMagicBytes(file, ext);
        return saveToFolder(file, FOLDER_CV, ext);
    }

    /**
     * Xóa tệp cục bộ cũ khi người dùng thay ảnh mới hoặc xóa bản ghi (bỏ qua URL bên ngoài).
     */
    public boolean xoaTepCu(String url) {
        return xoaTepCuTrongThuMuc(url, null);
    }

    /**
     * Chỉ xóa tệp cục bộ nếu nó nằm đúng trong thư mục con được phép (chống xóa chéo thư mục khác).
     */
    public boolean xoaTepCuTrongThuMuc(String url, String expectedSubFolder) {
        if (url == null || !url.startsWith(PUBLIC_PREFIX)) {
            return false;
        }
        String relative = url.substring(PUBLIC_PREFIX.length()).trim();
        if (relative.isEmpty() || relative.contains("..")) {
            return false;
        }
        if (expectedSubFolder != null && !relative.startsWith(expectedSubFolder + "/")) {
            return false;
        }
        Path baseDir = expectedSubFolder != null ? rootDir.resolve(expectedSubFolder).normalize() : rootDir;
        Path target = rootDir.resolve(relative).normalize();
        if (!target.startsWith(baseDir) || target.equals(baseDir)) {
            return false;
        }
        try {
            return Files.deleteIfExists(target);
        } catch (IOException ex) {
            log.warn("Không thể xóa tệp cũ {}: {}", url, ex.getMessage());
            return false;
        }
    }

    private void kiemTraMagicBytes(MultipartFile file, String ext) {
        byte[] header = new byte[12];
        int read;
        try (InputStream is = file.getInputStream()) {
            read = is.read(header);
        } catch (IOException ex) {
            throw new RuntimeException("Không thể đọc nội dung tệp tải lên.", ex);
        }

        boolean valid = switch (ext) {
            case ".jpg", ".jpeg" -> read >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case ".png" -> read >= 8
                    && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G'
                    && (header[4] & 0xFF) == 0x0D && (header[5] & 0xFF) == 0x0A
                    && (header[6] & 0xFF) == 0x1A && (header[7] & 0xFF) == 0x0A;
            case ".gif" -> read >= 6
                    && header[0] == 'G' && header[1] == 'I' && header[2] == 'F' && header[3] == '8'
                    && (header[4] == '7' || header[4] == '9') && header[5] == 'a';
            case ".webp" -> read >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            case ".pdf" -> read >= 5
                    && header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F' && header[4] == '-';
            default -> false;
        };

        if (!valid) {
            throw new IllegalArgumentException("Nội dung tệp không khớp với định dạng " + ext.toUpperCase(Locale.ROOT) + " khai báo.");
        }
    }

    private String extractExtension(String originalName) {
        String cleaned = StringUtils.cleanPath(originalName != null ? originalName : "");
        int dotIndex = cleaned.lastIndexOf(".");
        return dotIndex >= 0 ? cleaned.substring(dotIndex).toLowerCase(Locale.ROOT) : "";
    }

    private String saveToFolder(MultipartFile file, String subFolder, String ext) {
        try {
            Path targetDir = rootDir.resolve(subFolder).normalize();
            if (!targetDir.startsWith(rootDir)) {
                throw new IllegalArgumentException("Đường dẫn thư mục lưu tệp không hợp lệ.");
            }
            Files.createDirectories(targetDir);

            String uniqueFileName = UUID.randomUUID() + ext;
            Path targetLocation = targetDir.resolve(uniqueFileName).normalize();
            if (!targetLocation.startsWith(targetDir)) {
                throw new IllegalArgumentException("Đường dẫn lưu tệp không hợp lệ.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetLocation, StandardCopyOption.REPLACE_EXISTING);
            }
            return PUBLIC_PREFIX + subFolder + "/" + uniqueFileName;
        } catch (IOException ex) {
            throw new RuntimeException("Không thể lưu tệp tải lên vào thư mục " + subFolder, ex);
        }
    }
}
