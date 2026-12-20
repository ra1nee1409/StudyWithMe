package com.studywithme.service.impl;

import com.studywithme.dto.tutor.CapNhatKhoaHocRequest;
import com.studywithme.dto.tutor.TaoBaiHocRequest;
import com.studywithme.dto.tutor.TaoChuongHocRequest;
import com.studywithme.dto.tutor.TaoKhoaHocRequest;
import com.studywithme.entity.BaiHoc;
import com.studywithme.entity.ChuongHoc;
import com.studywithme.entity.DanhMuc;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.enums.admin.TrangThaiKhoaHoc;
import com.studywithme.entity.enums.giaovien.TrinhDoKhoaHoc;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.BaiHocRepository;
import com.studywithme.repository.ChuongHocRepository;
import com.studywithme.repository.DanhMucRepository;
import com.studywithme.repository.GhiDanhKhoaHocRepository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.KhoaHocRepository;
import com.studywithme.repository.TienDoBaiHocRepository;
import com.studywithme.service.FileStorageService;
import com.studywithme.service.TutorKhoaHocService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class TutorKhoaHocServiceImpl implements TutorKhoaHocService {

    private final KhoaHocRepository khoaHocRepository;
    private final ChuongHocRepository chuongHocRepository;
    private final BaiHocRepository baiHocRepository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final DanhMucRepository danhMucRepository;
    private final GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository;
    private final TienDoBaiHocRepository tienDoBaiHocRepository;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional(readOnly = true)
    public List<KhoaHoc> layDanhSachKhoaHocCuaGiangVien(Long giangVienId) {
        List<KhoaHoc> list = khoaHocRepository.findByGiangVienIdOrderByNgayTaoDesc(giangVienId);
        list.forEach(this::khoiTaoDeCuong);
        return list;
    }

    @Override
    @Transactional(readOnly = true)
    public KhoaHoc layChiTietKhoaHocCuaGiangVien(Long giangVienId, Long khoaHocId) {
        KhoaHoc kh = khoaHocRepository.findChiTietById(khoaHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khóa học #" + khoaHocId));

        kiemTraQuyenSoHuu(kh, giangVienId);
        khoiTaoDeCuong(kh);
        return kh;
    }

    @Override
    @Transactional
    public KhoaHoc taoKhoaHocMoi(Long giangVienId, TaoKhoaHocRequest request) {
        HoSoGiangVien giangVien = hoSoGiangVienRepository.findById(giangVienId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ giảng viên #" + giangVienId));

        DanhMuc danhMuc = danhMucRepository.findById(request.getDanhMucId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục môn học #" + request.getDanhMucId()));

        kiemTraGiaKhoaHoc(request.getGiaGoc(), request.getGiaKhuyenMai());

        String slug = taoSlugDuyNhat(request.getDuongDanSlug(), request.getTieuDe());

        String defaultThumbnail = "https://images.unsplash.com/photo-1516321318423-f06f85e504b3?w=800&auto=format&fit=crop&q=80";
        String anhDaiDien = (request.getAnhDaiDienKhoaHoc() != null && !request.getAnhDaiDienKhoaHoc().isBlank())
                ? chuanHoaDuongDanAnh(request.getAnhDaiDienKhoaHoc())
                : defaultThumbnail;

        KhoaHoc kh = KhoaHoc.builder()
                .tieuDe(request.getTieuDe().trim())
                .duongDanSlug(slug)
                .danhMuc(danhMuc)
                .giangVien(giangVien)
                .thePhanLoai(request.getThePhanLoai())
                .trinhDo(request.getTrinhDo() != null ? request.getTrinhDo() : TrinhDoKhoaHoc.MOI_TRINH_DO)
                .giaGoc(request.getGiaGoc())
                .giaKhuyenMai(request.getGiaKhuyenMai())
                .anhDaiDienKhoaHoc(anhDaiDien)
                .moTaChiTiet(request.getMoTaChiTiet())
                .trangThai(TrangThaiKhoaHoc.BAN_NHAP)
                .tongSoHocVien(0)
                .diemDanhGiaTrungBinh(BigDecimal.ZERO)
                .tongSoDanhGia(0)
                .build();

        KhoaHoc saved = khoaHocRepository.save(kh);
        log.info("Giảng viên #{} đã tạo khóa học mới: #{} - {}", giangVienId, saved.getId(), saved.getTieuDe());
        return saved;
    }

    @Override
    @Transactional
    @CacheEvict(value = "top8KhoaHocNoiBat", allEntries = true)
    public KhoaHoc capNhatKhoaHoc(Long giangVienId, Long khoaHocId, CapNhatKhoaHocRequest request) {
        KhoaHoc kh = khoaHocRepository.findChiTietById(khoaHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khóa học #" + khoaHocId));

        kiemTraQuyenSoHuu(kh, giangVienId);

        kiemTraGiaKhoaHoc(request.getGiaGoc(), request.getGiaKhuyenMai());

        DanhMuc danhMuc = danhMucRepository.findById(request.getDanhMucId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục #" + request.getDanhMucId()));

        kh.setTieuDe(request.getTieuDe().trim());
        kh.setDanhMuc(danhMuc);
        kh.setThePhanLoai(request.getThePhanLoai());
        kh.setTrinhDo(request.getTrinhDo() != null ? request.getTrinhDo() : TrinhDoKhoaHoc.MOI_TRINH_DO);
        kh.setGiaGoc(request.getGiaGoc());
        kh.setGiaKhuyenMai(request.getGiaKhuyenMai());
        String anhCu = kh.getAnhDaiDienKhoaHoc();
        if (request.getAnhDaiDienKhoaHoc() != null && !request.getAnhDaiDienKhoaHoc().isBlank()) {
            String anhMoi = chuanHoaDuongDanAnh(request.getAnhDaiDienKhoaHoc());
            if (anhMoi != null && anhMoi.startsWith("/uploads/courses/")
                    && khoaHocRepository.existsByAnhDaiDienKhoaHocAndIdNot(anhMoi, kh.getId())) {
                throw new IllegalArgumentException("Đường dẫn ảnh khóa học nội bộ đang thuộc về khóa học khác.");
            }
            kh.setAnhDaiDienKhoaHoc(anhMoi);
        }
        kh.setMoTaChiTiet(request.getMoTaChiTiet());

        KhoaHoc saved = khoaHocRepository.save(kh);
        if (anhCu != null && !anhCu.equals(saved.getAnhDaiDienKhoaHoc())
                && !khoaHocRepository.existsByAnhDaiDienKhoaHoc(anhCu)) {
            fileStorageService.xoaTepCuTrongThuMuc(anhCu, FileStorageService.FOLDER_COURSES);
        }
        khoiTaoDeCuong(saved);
        return saved;
    }

    @Override
    @Transactional
    @CacheEvict(value = "top8KhoaHocNoiBat", allEntries = true)
    public KhoaHoc guiKiemDuyet(Long giangVienId, Long khoaHocId) {
        KhoaHoc kh = khoaHocRepository.findChiTietById(khoaHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khóa học #" + khoaHocId));

        kiemTraQuyenSoHuu(kh, giangVienId);

        if (kh.getTrangThai() == TrangThaiKhoaHoc.DA_XUAT_BAN) {
            throw new IllegalStateException("Khóa học đã được xuất bản, không thể gửi kiểm duyệt lại.");
        }
        if (kh.getTrangThai() == TrangThaiKhoaHoc.CHO_DUYET) {
            throw new IllegalStateException("Khóa học đang ở trạng thái chờ kiểm duyệt.");
        }

        if (chuongHocRepository.findByKhoaHocIdOrderByThuTuSapXepAsc(khoaHocId).isEmpty()) {
            throw new IllegalArgumentException("Khóa học cần có ít nhất 1 chương học trước khi gửi phê duyệt.");
        }

        long totalLessons = baiHocRepository.countByChuongHocKhoaHocId(khoaHocId);
        if (totalLessons == 0) {
            throw new IllegalArgumentException("Khóa học cần có ít nhất 1 bài học video trước khi gửi phê duyệt.");
        }

        kh.setTrangThai(TrangThaiKhoaHoc.CHO_DUYET);
        kh.setLyDoTuChoi(null); // Xóa lý do từ chối cũ nếu có

        KhoaHoc updated = khoaHocRepository.save(kh);
        khoiTaoDeCuong(updated);
        log.info("Khóa học #{} đã được gửi phê duyệt sang Admin bởi Giảng viên #{}", khoaHocId, giangVienId);
        return updated;
    }

    @Override
    @Transactional
    @CacheEvict(value = "top8KhoaHocNoiBat", allEntries = true)
    public void xoaKhoaHoc(Long giangVienId, Long khoaHocId) {
        KhoaHoc kh = khoaHocRepository.findById(khoaHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khóa học #" + khoaHocId));

        kiemTraQuyenSoHuu(kh, giangVienId);

        if (kh.getTrangThai() == TrangThaiKhoaHoc.DA_XUAT_BAN && kh.getTongSoHocVien() != null && kh.getTongSoHocVien() > 0) {
            throw new IllegalStateException("Không thể xóa khóa học đã xuất bản và đang có học viên theo học.");
        }

        khoaHocRepository.delete(kh);
        log.info("Đã xóa khóa học #{} của Giảng viên #{}", khoaHocId, giangVienId);
    }

    @Override
    @Transactional
    public ChuongHoc themChuongHoc(Long giangVienId, Long khoaHocId, TaoChuongHocRequest request) {
        KhoaHoc kh = khoaHocRepository.findById(khoaHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khóa học #" + khoaHocId));

        kiemTraQuyenSoHuu(kh, giangVienId);

        int nextOrder = (kh.getDanhSachChuongHoc() != null && !kh.getDanhSachChuongHoc().isEmpty())
                ? kh.getDanhSachChuongHoc().stream()
                        .mapToInt(c -> c.getThuTuSapXep() != null ? c.getThuTuSapXep() : 0)
                        .max().orElse(0) + 1
                : 1;
        int thuTu = (request.getThuTuSapXep() != null && request.getThuTuSapXep() > 0)
                ? request.getThuTuSapXep()
                : nextOrder;

        ChuongHoc chuong = ChuongHoc.builder()
                .khoaHoc(kh)
                .tieuDeChuong(request.getTieuDeChuong().trim())
                .thuTuSapXep(thuTu)
                .build();

        return chuongHocRepository.save(chuong);
    }

    @Override
    @Transactional
    public ChuongHoc capNhatChuongHoc(Long giangVienId, Long chuongHocId, TaoChuongHocRequest request) {
        ChuongHoc chuong = chuongHocRepository.findById(chuongHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chương học #" + chuongHocId));

        kiemTraQuyenSoHuu(chuong.getKhoaHoc(), giangVienId);

        chuong.setTieuDeChuong(request.getTieuDeChuong().trim());
        if (request.getThuTuSapXep() != null && request.getThuTuSapXep() > 0) {
            chuong.setThuTuSapXep(request.getThuTuSapXep());
        }
        ChuongHoc saved = chuongHocRepository.save(chuong);
        if (saved.getDanhSachBaiHoc() != null) {
            saved.getDanhSachBaiHoc().size();
        }
        return saved;
    }

    @Override
    @Transactional
    public void xoaChuongHoc(Long giangVienId, Long chuongHocId) {
        ChuongHoc chuong = chuongHocRepository.findById(chuongHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chương học #" + chuongHocId));

        kiemTraQuyenSoHuu(chuong.getKhoaHoc(), giangVienId);
        kiemTraKhongXoaNoiDungDaCoHocVien(chuong.getKhoaHoc());
        tienDoBaiHocRepository.deleteByBaiHocChuongHocId(chuongHocId);
        chuongHocRepository.delete(chuong);
    }

    @Override
    @Transactional
    public BaiHoc themBaiHoc(Long giangVienId, Long chuongHocId, TaoBaiHocRequest request) {
        ChuongHoc chuong = chuongHocRepository.findById(chuongHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chương học #" + chuongHocId));

        kiemTraQuyenSoHuu(chuong.getKhoaHoc(), giangVienId);

        int nextLessonOrder = (chuong.getDanhSachBaiHoc() != null && !chuong.getDanhSachBaiHoc().isEmpty())
                ? chuong.getDanhSachBaiHoc().stream()
                        .mapToInt(b -> b.getThuTuSapXep() != null ? b.getThuTuSapXep() : 0)
                        .max().orElse(0) + 1
                : 1;
        int thuTu = (request.getThuTuSapXep() != null && request.getThuTuSapXep() > 0)
                ? request.getThuTuSapXep()
                : nextLessonOrder;

        int thoiLuong = (request.getThoiLuongGiay() != null && request.getThoiLuongGiay() >= 0)
                ? request.getThoiLuongGiay()
                : 600;

        BaiHoc baiHoc = BaiHoc.builder()
                .chuongHoc(chuong)
                .tieuDeBaiHoc(request.getTieuDeBaiHoc().trim())
                .linkVideo(chuanHoaLinkVideo(request.getLinkVideo()))
                .thoiLuongGiay(thoiLuong)
                .choPhepHocThu(request.getChoPhepHocThu() != null ? request.getChoPhepHocThu() : false)
                .thuTuSapXep(thuTu)
                .build();

        return baiHocRepository.save(baiHoc);
    }

    @Override
    @Transactional
    public BaiHoc capNhatBaiHoc(Long giangVienId, Long baiHocId, TaoBaiHocRequest request) {
        BaiHoc baiHoc = baiHocRepository.findById(baiHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài học #" + baiHocId));

        kiemTraQuyenSoHuu(baiHoc.getChuongHoc().getKhoaHoc(), giangVienId);

        baiHoc.setTieuDeBaiHoc(request.getTieuDeBaiHoc().trim());
        baiHoc.setLinkVideo(chuanHoaLinkVideo(request.getLinkVideo()));
        if (request.getThoiLuongGiay() != null && request.getThoiLuongGiay() >= 0) {
            baiHoc.setThoiLuongGiay(request.getThoiLuongGiay());
        }
        if (request.getChoPhepHocThu() != null) {
            baiHoc.setChoPhepHocThu(request.getChoPhepHocThu());
        }
        if (request.getThuTuSapXep() != null && request.getThuTuSapXep() > 0) {
            baiHoc.setThuTuSapXep(request.getThuTuSapXep());
        }
        return baiHocRepository.save(baiHoc);
    }

    private String chuanHoaLinkVideo(String rawLink) {
        String link = rawLink != null ? rawLink.trim() : "";
        if (!link.matches("(?i)^https?://.+")) {
            throw new IllegalArgumentException("Đường dẫn video bài học phải bắt đầu bằng http:// hoặc https://");
        }
        return link;
    }

    @Override
    @Transactional
    public void xoaBaiHoc(Long giangVienId, Long baiHocId) {
        BaiHoc baiHoc = baiHocRepository.findById(baiHocId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài học #" + baiHocId));

        kiemTraQuyenSoHuu(baiHoc.getChuongHoc().getKhoaHoc(), giangVienId);
        kiemTraKhongXoaNoiDungDaCoHocVien(baiHoc.getChuongHoc().getKhoaHoc());
        tienDoBaiHocRepository.deleteByBaiHocId(baiHocId);
        baiHocRepository.delete(baiHoc);
    }

    private void kiemTraKhongXoaNoiDungDaCoHocVien(KhoaHoc khoaHoc) {
        if (khoaHoc != null
                && khoaHoc.getTrangThai() == TrangThaiKhoaHoc.DA_XUAT_BAN
                && ghiDanhKhoaHocRepository.existsByKhoaHocId(khoaHoc.getId())) {
            throw new IllegalStateException(
                    "Không thể xóa chương hoặc bài học của khóa đã xuất bản và đã có học viên ghi danh. Hãy chỉnh sửa nội dung thay vì xóa.");
        }
    }

    private void khoiTaoDeCuong(KhoaHoc khoaHoc) {
        if (khoaHoc.getDanhSachChuongHoc() != null) {
            khoaHoc.getDanhSachChuongHoc().forEach(chuong -> {
                if (chuong.getDanhSachBaiHoc() != null) {
                    chuong.getDanhSachBaiHoc().size();
                }
            });
        }
    }

    private void kiemTraQuyenSoHuu(KhoaHoc khoaHoc, Long giangVienId) {
        if (khoaHoc.getGiangVien() == null || !khoaHoc.getGiangVien().getId().equals(giangVienId)) {
            throw new AccessDeniedException("Bạn không có quyền quản lý khóa học này.");
        }
    }

    private void kiemTraGiaKhoaHoc(BigDecimal giaGoc, BigDecimal giaKhuyenMai) {
        if (giaGoc == null || giaGoc.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Giá gốc khóa học phải lớn hơn hoặc bằng 0.");
        }
        if (giaKhuyenMai != null) {
            if (giaKhuyenMai.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Giá khuyến mãi không được âm.");
            }
            if (giaKhuyenMai.compareTo(giaGoc) > 0) {
                throw new IllegalArgumentException("Giá khuyến mãi không được lớn hơn giá gốc.");
            }
        }
    }

    private String taoSlugDuyNhat(String inputSlug, String tieuDe) {
        String base = (inputSlug != null && !inputSlug.isBlank()) ? toSlug(inputSlug) : toSlug(tieuDe);
        if (base.isBlank()) {
            base = "khoa-hoc-" + UUID.randomUUID().toString().substring(0, 8);
        }
        if (base.length() > 240) {
            base = base.substring(0, 240);
        }

        String candidate = base;
        int count = 1;
        while (khoaHocRepository.existsByDuongDanSlug(candidate)) {
            candidate = base + "-" + (++count);
        }
        return candidate;
    }

    private String toSlug(String input) {
        if (input == null || input.isBlank()) return "";
        String normalized = Normalizer.normalize(input.trim().toLowerCase(), Normalizer.Form.NFD);
        String slug = Pattern.compile("\\p{InCombiningDiacriticalMarks}+").matcher(normalized).replaceAll("");
        slug = slug.replace("đ", "d").replace("Đ", "d");
        slug = Pattern.compile("[^a-z0-9\\s-]").matcher(slug).replaceAll("");
        slug = Pattern.compile("[\\s-]+").matcher(slug).replaceAll("-");
        slug = Pattern.compile("^-+|-+$").matcher(slug).replaceAll("");
        return slug;
    }

    private String chuanHoaDuongDanAnh(String rawUrl) {
        String trimmed = rawUrl.trim();
        boolean isExternal = trimmed.matches("^https?://.+");
        boolean isAllowedLocal = trimmed.startsWith("/uploads/courses/") || trimmed.startsWith("/images/");
        if ((!isExternal && !isAllowedLocal) || trimmed.contains("..")) {
            throw new IllegalArgumentException("Đường dẫn ảnh bìa khóa học không hợp lệ.");
        }
        return trimmed;
    }
}

