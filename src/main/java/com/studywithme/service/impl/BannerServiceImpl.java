package com.studywithme.service.impl;

import com.studywithme.dto.request.BannerRequest;
import com.studywithme.entity.BannerQuangCao;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.BannerQuangCaoRepository;
import com.studywithme.service.BannerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class BannerServiceImpl implements BannerService {

    private static final Logger logger = LoggerFactory.getLogger(BannerServiceImpl.class);
    private static final Set<String> ALLOWED_IMAGE_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");
    private final BannerQuangCaoRepository bannerQuangCaoRepository;

    public BannerServiceImpl(BannerQuangCaoRepository bannerQuangCaoRepository) {
        this.bannerQuangCaoRepository = bannerQuangCaoRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BannerQuangCao> layTatCaBanner() {
        return bannerQuangCaoRepository.findAllByOrderByThuTuHienThiAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BannerQuangCao> layBannerDangKichHoat() {
        return bannerQuangCaoRepository.findByKichHoatTrueOrderByThuTuHienThiAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public BannerQuangCao layBannerTheoId(Long id) {
        return bannerQuangCaoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy banner với ID: " + id));
    }

    @Override
    @Transactional
    public BannerQuangCao themBanner(BannerRequest request, MultipartFile file) {
        if (request == null || !StringUtils.hasText(request.getTieuDe())) {
            throw new IllegalArgumentException("Tiêu đề banner không được để trống.");
        }
        String linkAnh = luuAnhHoacLayLink(request.getLinkAnhBanner(), file);

        if (!StringUtils.hasText(linkAnh)) {
            throw new IllegalArgumentException("Vui lòng tải lên ảnh banner hoặc cung cấp đường dẫn ảnh URL.");
        }

        String linkChuyenHuong = sanitizeRedirectUrl(request.getLinkChuyenHuong());

        BannerQuangCao banner = BannerQuangCao.builder()
                .tieuDe(request.getTieuDe().trim())
                .linkAnhBanner(linkAnh)
                .linkChuyenHuong(linkChuyenHuong)
                .thuTuHienThi(request.getThuTuHienThi() != null ? request.getThuTuHienThi() : 0)
                .kichHoat(request.getKichHoat() != null ? request.getKichHoat() : true)
                .build();

        return bannerQuangCaoRepository.save(banner);
    }

    @Override
    @Transactional
    public BannerQuangCao capNhatBanner(Long id, BannerRequest request, MultipartFile file) {
        BannerQuangCao banner = layBannerTheoId(id);

        if (StringUtils.hasText(request.getTieuDe())) {
            banner.setTieuDe(request.getTieuDe().trim());
        }

        String linkAnhMoi = luuAnhHoacLayLink(request.getLinkAnhBanner(), file);
        if (StringUtils.hasText(linkAnhMoi)) {
            banner.setLinkAnhBanner(linkAnhMoi);
        }

        if (request.getLinkChuyenHuong() != null) {
            banner.setLinkChuyenHuong(sanitizeRedirectUrl(request.getLinkChuyenHuong()));
        }

        if (request.getThuTuHienThi() != null) {
            banner.setThuTuHienThi(request.getThuTuHienThi());
        }

        if (request.getKichHoat() != null) {
            banner.setKichHoat(request.getKichHoat());
        }

        return bannerQuangCaoRepository.save(banner);
    }

    @Override
    @Transactional
    public BannerQuangCao doiTrangThaiKichHoat(Long id) {
        BannerQuangCao banner = layBannerTheoId(id);
        banner.setKichHoat(!Boolean.TRUE.equals(banner.getKichHoat()));
        return bannerQuangCaoRepository.save(banner);
    }

    @Override
    @Transactional
    public void xoaBanner(Long id) {
        BannerQuangCao banner = layBannerTheoId(id);
        bannerQuangCaoRepository.delete(banner);
    }

    private String sanitizeRedirectUrl(String rawUrl) {
        if (!StringUtils.hasText(rawUrl)) return "#";
        String trimmed = rawUrl.trim();
        if ("#".equals(trimmed) || trimmed.matches("^(https?://|/(?!/)).+")) {
            return trimmed;
        }
        throw new IllegalArgumentException("Đường dẫn chuyển hướng banner không hợp lệ.");
    }

    private String luuAnhHoacLayLink(String linkAnhFromBody, MultipartFile file) {
        if (file != null && !file.isEmpty()) {
            String originalFileName = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "banner.png");
            int dotIndex = originalFileName.lastIndexOf(".");
            String fileExtension = dotIndex >= 0 ? originalFileName.substring(dotIndex).toLowerCase(Locale.ROOT) : "";
            if (!ALLOWED_IMAGE_EXTENSIONS.contains(fileExtension)) {
                throw new IllegalArgumentException("Chỉ chấp nhận tệp ảnh banner định dạng JPG, JPEG, PNG, WEBP hoặc GIF.");
            }
            String contentType = file.getContentType();
            if (contentType != null && !contentType.isBlank()
                    && (!contentType.toLowerCase(Locale.ROOT).startsWith("image/") || contentType.toLowerCase(Locale.ROOT).contains("svg"))) {
                throw new IllegalArgumentException("Định dạng nội dung tệp ảnh banner không hợp lệ.");
            }
            try {
                Path uploadDir = Paths.get("uploads", "banners").toAbsolutePath().normalize();
                if (!Files.exists(uploadDir)) {
                    Files.createDirectories(uploadDir);
                }

                String uniqueFileName = UUID.randomUUID() + fileExtension;
                Path targetLocation = uploadDir.resolve(uniqueFileName).normalize();
                if (!targetLocation.startsWith(uploadDir)) {
                    throw new IllegalArgumentException("Đường dẫn lưu tệp không hợp lệ.");
                }

                try (InputStream inputStream = file.getInputStream()) {
                    Files.copy(inputStream, targetLocation, StandardCopyOption.REPLACE_EXISTING);
                }

                return "/uploads/banners/" + uniqueFileName;
            } catch (IOException ex) {
                logger.error("Lỗi khi lưu file ảnh banner: ", ex);
                throw new RuntimeException("Không thể lưu file ảnh banner tải lên", ex);
            }
        }

        if (StringUtils.hasText(linkAnhFromBody)) {
            String trimmed = linkAnhFromBody.trim();
            if (!trimmed.matches("^(https?://|/(?!/)).+")) {
                throw new IllegalArgumentException("Link ảnh banner phải bắt đầu bằng http://, https:// hoặc đường dẫn nội bộ hợp lệ.");
            }
            return trimmed;
        }
        return null;
    }
}
