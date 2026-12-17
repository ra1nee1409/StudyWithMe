package com.studywithme.service.impl;

import com.studywithme.dto.request.BannerRequest;
import com.studywithme.entity.BannerQuangCao;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.BannerQuangCaoRepository;
import com.studywithme.service.BannerService;
import com.studywithme.service.FileStorageService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class BannerServiceImpl implements BannerService {

    private final BannerQuangCaoRepository bannerQuangCaoRepository;
    private final FileStorageService fileStorageService;

    public BannerServiceImpl(BannerQuangCaoRepository bannerQuangCaoRepository,
                             FileStorageService fileStorageService) {
        this.bannerQuangCaoRepository = bannerQuangCaoRepository;
        this.fileStorageService = fileStorageService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BannerQuangCao> layTatCaBanner() {
        return bannerQuangCaoRepository.findAllByOrderByThuTuHienThiAsc();
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable("bannersKichHoat")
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
    @CacheEvict(value = "bannersKichHoat", allEntries = true)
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
    @CacheEvict(value = "bannersKichHoat", allEntries = true)
    public BannerQuangCao capNhatBanner(Long id, BannerRequest request, MultipartFile file) {
        BannerQuangCao banner = layBannerTheoId(id);

        if (StringUtils.hasText(request.getTieuDe())) {
            banner.setTieuDe(request.getTieuDe().trim());
        }

        String anhCu = banner.getLinkAnhBanner();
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

        BannerQuangCao saved = bannerQuangCaoRepository.save(banner);
        if (StringUtils.hasText(anhCu) && !anhCu.equals(saved.getLinkAnhBanner())) {
            fileStorageService.xoaTepCu(anhCu);
        }
        return saved;
    }

    @Override
    @Transactional
    @CacheEvict(value = "bannersKichHoat", allEntries = true)
    public BannerQuangCao doiTrangThaiKichHoat(Long id) {
        BannerQuangCao banner = layBannerTheoId(id);
        banner.setKichHoat(!Boolean.TRUE.equals(banner.getKichHoat()));
        return bannerQuangCaoRepository.save(banner);
    }

    @Override
    @Transactional
    @CacheEvict(value = "bannersKichHoat", allEntries = true)
    public void xoaBanner(Long id) {
        BannerQuangCao banner = layBannerTheoId(id);
        String anhCu = banner.getLinkAnhBanner();
        bannerQuangCaoRepository.delete(banner);
        fileStorageService.xoaTepCu(anhCu);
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
            return fileStorageService.luuAnh(file, FileStorageService.FOLDER_BANNERS);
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
