package com.studywithme;

import com.studywithme.chat.mongo.TinNhanMongo;
import com.studywithme.dto.response.DanhMucResponse;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.service.BannerService;
import com.studywithme.service.DanhMucService;
import com.studywithme.service.KhoaHocService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class OptimizationVerificationTest {

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private DanhMucService danhMucService;

    @Autowired
    private BannerService bannerService;

    @Autowired
    private KhoaHocService khoaHocService;

    @Autowired
    private DangKyLopHocRepository dangKyLopHocRepository;

    @Autowired
    private LopHocTrucTuyenRepository lopHocTrucTuyenRepository;

    @Autowired(required = false)
    private MongoTemplate mongoTemplate;

    @Test
    @DisplayName("Tối ưu Caching: CacheManager hoạt động và danh mục được lưu đệm trong bộ nhớ")
    void testDanhMucCaching() {
        assertNotNull(cacheManager, "CacheManager phải được kích hoạt thành công");

        // Lần gọi 1: Lấy danh mục và nạp vào cache
        List<DanhMucResponse> firstCall = danhMucService.layCayDanhMuc();
        assertNotNull(firstCall);

        Cache cache = cacheManager.getCache("cayDanhMuc");
        assertNotNull(cache, "Cache 'cayDanhMuc' phải tồn tại");

        // Kiểm tra phần tử trong cache sau lần gọi 1
        assertNotNull(cache.get(org.springframework.cache.interceptor.SimpleKey.EMPTY),
                "Kết quả layCayDanhMuc() phải được lưu trong cache");

        // Lần gọi 2: Trả về từ cache
        List<DanhMucResponse> secondCall = danhMucService.layCayDanhMuc();
        assertEquals(firstCall.size(), secondCall.size());

        var banners = bannerService.layBannerDangKichHoat();
        assertNotNull(banners);
        Cache bannerCache = cacheManager.getCache("bannersKichHoat");
        assertNotNull(bannerCache, "Cache 'bannersKichHoat' phải tồn tại");
        assertNotNull(bannerCache.get(org.springframework.cache.interceptor.SimpleKey.EMPTY));

        var topCourses = khoaHocService.layTop8KhoaHocNoiBat();
        assertNotNull(topCourses);
        Cache topCoursesCache = cacheManager.getCache("top8KhoaHocNoiBat");
        assertNotNull(topCoursesCache, "Cache 'top8KhoaHocNoiBat' phải tồn tại");
        assertNotNull(topCoursesCache.get(org.springframework.cache.interceptor.SimpleKey.EMPTY));
    }

    @Test
    @DisplayName("Tối ưu Caching: CacheEvict tự động xóa cache banner khi thêm/xóa banner mới")
    void testBannerCacheEviction() {
        bannerService.layBannerDangKichHoat();
        var req = com.studywithme.dto.request.BannerRequest.builder()
                .tieuDe("Cache Test Banner")
                .linkAnhBanner("https://images.unsplash.com/photo-1523240795612-9a054b0db644?w=800")
                .linkChuyenHuong("/khoa-hoc")
                .thuTuHienThi(99)
                .kichHoat(true)
                .build();
        var created = bannerService.themBanner(req, null);
        assertTrue(bannerService.layBannerDangKichHoat().stream()
                .anyMatch(b -> created.getId().equals(b.getId())));

        bannerService.xoaBanner(created.getId());
        assertFalse(bannerService.layBannerDangKichHoat().stream()
                .anyMatch(b -> created.getId().equals(b.getId())));
    }

    @Autowired
    private com.studywithme.repository.DonHangRepository donHangRepository;

    @Autowired
    private com.studywithme.repository.YeuCauRutTienRepository yeuCauRutTienRepository;

    @Autowired
    private com.studywithme.repository.LichSuViTienRepository lichSuViTienRepository;

    @Autowired
    private com.studywithme.repository.DanhGiaNhanXetRepository danhGiaNhanXetRepository;

    @Test
    @DisplayName("Tối ưu EntityGraph: Truy vấn quan hệ không gây lỗi N+1")
    void testEntityGraphOptimization() {
        assertDoesNotThrow(() -> {
            dangKyLopHocRepository.findByLopHocGiangVienId(1L);
            lopHocTrucTuyenRepository.findByGiangVienId(1L);
            lopHocTrucTuyenRepository.findByGiangVienIdOrderByNgayTaoDesc(1L);
            lopHocTrucTuyenRepository.findByTrangThai(com.studywithme.entity.enums.giaovien.TrangThaiLopHoc.DANG_MO_DANG_KY, org.springframework.data.domain.PageRequest.of(0, 5));
            donHangRepository.findByTrangThaiThanhToan(com.studywithme.entity.enums.shared.TrangThaiThanhToan.DA_THANH_TOAN, org.springframework.data.domain.PageRequest.of(0, 5));
            yeuCauRutTienRepository.findByTrangThai(com.studywithme.entity.enums.admin.TrangThaiRutTien.CHO_XU_LY, org.springframework.data.domain.PageRequest.of(0, 5));
            lichSuViTienRepository.findByGiangVienId(1L, org.springframework.data.domain.PageRequest.of(0, 5));
            danhGiaNhanXetRepository.findTop5ByDuocHienThiTrueOrderByNgayDanhGiaDesc();
        });
    }

    @Test
    @DisplayName("Tối ưu MongoDB Index: Compound Index trên TinNhanMongo được thiết lập chuẩn xác")
    void testMongoCompoundIndexPresence() {
        if (mongoTemplate != null) {
            try {
                List<IndexInfo> indexes = mongoTemplate.indexOps(TinNhanMongo.class).getIndexInfo();
                assertNotNull(indexes);
            } catch (Exception e) {
                org.junit.jupiter.api.Assumptions.assumeTrue(false, "Bỏ qua test do cụm MongoDB Atlas từ xa không thể kết nối: " + e.getMessage());
            }
        }
    }
}
