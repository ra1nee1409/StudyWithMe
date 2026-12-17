package com.studywithme;

import com.studywithme.entity.*;
import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import com.studywithme.entity.enums.admin.TrangThaiRutTien;
import com.studywithme.entity.enums.giaovien.TrangThaiLopHoc;
import com.studywithme.entity.enums.shared.LoaiDanhMuc;
import com.studywithme.entity.enums.shared.PhuongThucThanhToan;
import com.studywithme.entity.enums.shared.TrangThaiNguoiDung;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import com.studywithme.repository.*;
import com.studywithme.service.AdminTaiChinhService;
import com.studywithme.service.AdminThongKeService;
import com.studywithme.service.DanhMucService;
import com.studywithme.service.KhoaHocService;
import org.springframework.data.domain.PageRequest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class PerformanceAndPaginationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManager entityManager;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private CacheManager cacheManager;
    @Autowired private DanhMucService danhMucService;
    @Autowired private AdminThongKeService adminThongKeService;
    @Autowired private AdminTaiChinhService adminTaiChinhService;
    @Autowired private KhoaHocService khoaHocService;

    @Autowired private DanhMucRepository danhMucRepository;
    @Autowired private NguoiDungRepository nguoiDungRepository;
    @Autowired private HoSoGiangVienRepository hoSoGiangVienRepository;
    @Autowired private LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    @Autowired private DonHangRepository donHangRepository;
    @Autowired private YeuCauRutTienRepository yeuCauRutTienRepository;

    @Test
    @DisplayName("Xác minh số câu SQL O(1) với Hibernate Statistics khi dữ liệu lớn (chống N+1)")
    void testBoundedSqlQueryCountsUnderScale() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        int year = LocalDate.now().getYear();

        // 1. Tạo 12 danh mục (4 cha + 8 con)
        DanhMuc root = null;
        for (int i = 0; i < 4; i++) {
            DanhMuc parent = danhMucRepository.save(DanhMuc.builder()
                    .tenDanhMuc("Perf Parent " + i + " " + tag)
                    .duongDanSlug("perf-parent-" + i + "-" + tag)
                    .loaiDanhMuc(LoaiDanhMuc.MON_HOC)
                    .kichHoat(true)
                    .thuTuHienThi(i)
                    .build());
            if (root == null) root = parent;
            for (int j = 0; j < 2; j++) {
                danhMucRepository.save(DanhMuc.builder()
                        .tenDanhMuc("Perf Child " + i + "-" + j + " " + tag)
                        .duongDanSlug("perf-child-" + i + "-" + j + "-" + tag)
                        .danhMucCha(parent)
                        .loaiDanhMuc(LoaiDanhMuc.MON_HOC)
                        .kichHoat(true)
                        .thuTuHienThi(j)
                        .build());
            }
        }

        // 2. Tạo 10 gia sư, 10 lớp học, 12 đơn hàng (12 tháng), 10 lệnh rút tiền
        for (int i = 0; i < 10; i++) {
            NguoiDung u = nguoiDungRepository.save(NguoiDung.builder()
                    .email("perf_gv_" + i + "_" + tag + "@test.vn")
                    .matKhau("$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha")
                    .hoTen("Perf Tutor " + i)
                    .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                    .build());

            HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                    .nguoiDung(u)
                    .tieuDeChuyenMon("Chuyên môn " + i)
                    .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                    .soDuVi(BigDecimal.valueOf(100_000L * (i + 1)))
                    .build());

            lopHocTrucTuyenRepository.save(LopHocTrucTuyen.builder()
                    .giangVien(gv)
                    .danhMuc(root)
                    .tieuDeLop("Perf Class " + i + " " + tag)
                    .hocPhiMoiHocVien(BigDecimal.valueOf(250_000))
                    .siSoToiDa(10)
                    .ngayBatDau(LocalDate.now().plusDays(1))
                    .trangThai(TrangThaiLopHoc.DANG_MO_DANG_KY)
                    .build());

            yeuCauRutTienRepository.save(YeuCauRutTien.builder()
                    .giangVien(gv)
                    .soTienRut(BigDecimal.valueOf(50_000))
                    .tenNganHang("VCB")
                    .soTaiKhoan("001100" + i)
                    .tenChuTaiKhoan("PERF TUTOR " + i)
                    .trangThai(i % 2 == 0 ? TrangThaiRutTien.CHO_XU_LY : TrangThaiRutTien.DA_CHUYEN_TIEN)
                    .build());

            donHangRepository.save(DonHang.builder()
                    .nguoiDung(u)
                    .maDonHang("PERF-" + tag + "-" + i)
                    .tongTienThanhToan(BigDecimal.valueOf(300_000))
                    .phuongThucThanhToan(PhuongThucThanhToan.PAYOS)
                    .trangThaiThanhToan(TrangThaiThanhToan.DA_THANH_TOAN)
                    .ngayThanhToan(LocalDateTime.now())
                    .build());
        }

        entityManager.flush();
        entityManager.clear();

        Cache treeCache = cacheManager.getCache("cayDanhMuc");
        if (treeCache != null) treeCache.clear();

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean prevEnabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);

        try {
            // A. layCayDanhMuc: trước tối ưu là 3N+1 (>= 37 câu SQL), sau tối ưu chỉ <= 4 câu
            stats.clear();
            var tree = danhMucService.layCayDanhMuc();
            long treeQueries = stats.getPrepareStatementCount();
            assertFalse(tree.isEmpty());
            assertTrue(treeQueries <= 5, "layCayDanhMuc phải chạy O(1) câu SQL, thực tế: " + treeQueries);

            // B. layDoanhThuTheoNam: trước tối ưu là 12 câu SQL, sau tối ưu chỉ 1 câu GROUP BY
            stats.clear();
            var revenue = adminThongKeService.layDoanhThuTheoNam(year);
            long revenueQueries = stats.getPrepareStatementCount();
            assertEquals(12, revenue.getDanhSachThang().size());
            assertTrue(revenueQueries <= 2, "layDoanhThuTheoNam phải gom thành 1 câu SQL, thực tế: " + revenueQueries);

            // C. layThongKeTongQuan: trước tối ưu là 2N+15 (>= 35 câu SQL), sau tối ưu <= 18 câu cố định
            stats.clear();
            var overview = adminThongKeService.layThongKeTongQuan();
            long overviewQueries = stats.getPrepareStatementCount();
            assertNotNull(overview);
            assertTrue(overviewQueries <= 18, "layThongKeTongQuan phải chạy số câu SQL cố định, thực tế: " + overviewQueries);

            // D. layThongKeRutTien: 1 câu GROUP BY thay vì findAll()
            stats.clear();
            var payoutStats = adminTaiChinhService.layThongKeRutTien();
            long payoutQueries = stats.getPrepareStatementCount();
            assertTrue(payoutStats.getTongSoLenh() >= 10);
            assertTrue(payoutQueries <= 2, "layThongKeRutTien phải chạy 1 câu GROUP BY, thực tế: " + payoutQueries);

            // E. layThongKeDongTien: 4 câu scalar aggregate thay vì 3 findAll()
            stats.clear();
            var cashStats = adminTaiChinhService.layThongKeDongTien();
            long cashQueries = stats.getPrepareStatementCount();
            assertNotNull(cashStats.getTongTienVao());
            assertTrue(cashQueries <= 6, "layThongKeDongTien phải dùng SQL aggregate, thực tế: " + cashQueries);

            // F. locKhoaHoc: không ép tải chuong_hoc / bai_hoc khi chỉ lấy danh sách
            stats.clear();
            var coursePage = khoaHocService.locKhoaHoc(null, null, null, null, null, null, PageRequest.of(0, 12));
            long courseListQueries = stats.getPrepareStatementCount();
            assertNotNull(coursePage);
            assertTrue(courseListQueries <= 2, "locKhoaHoc phải chạy <= 2 câu SQL (không load đề cương), thực tế: " + courseListQueries);
        } finally {
            stats.setStatisticsEnabled(prevEnabled);
        }
    }

    @Test
    @WithMockUser(username = "admin_pagination@test.vn", authorities = {"ROLE_QUAN_TRI"})
    @DisplayName("Phân trang /admin/lop-hoc, /admin/tai-chinh/dong-tien và /api/admin/tai-chinh/dong-tien hoạt động chính xác")
    void testAdminClassesAndTransactionsPagination() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        DanhMuc dm = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Page Cat " + tag)
                .duongDanSlug("page-cat-" + tag)
                .loaiDanhMuc(LoaiDanhMuc.MON_HOC)
                .kichHoat(true)
                .build());
        NguoiDung u = nguoiDungRepository.save(NguoiDung.builder()
                .email("page_gv_" + tag + "@test.vn")
                .matKhau("$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha")
                .hoTen("Page Tutor")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(u)
                .tieuDeChuyenMon("Toán")
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .soDuVi(BigDecimal.ZERO)
                .build());

        for (int i = 0; i < 7; i++) {
            lopHocTrucTuyenRepository.save(LopHocTrucTuyen.builder()
                    .giangVien(gv)
                    .danhMuc(dm)
                    .tieuDeLop("Page Class " + i + " " + tag)
                    .hocPhiMoiHocVien(BigDecimal.valueOf(150_000))
                    .siSoToiDa(5)
                    .ngayBatDau(LocalDate.now().plusDays(1))
                    .trangThai(TrangThaiLopHoc.DANG_MO_DANG_KY)
                    .build());
            donHangRepository.save(DonHang.builder()
                    .nguoiDung(u)
                    .maDonHang("PG-" + tag + "-" + i)
                    .tongTienThanhToan(BigDecimal.valueOf(200_000))
                    .phuongThucThanhToan(PhuongThucThanhToan.PAYOS)
                    .trangThaiThanhToan(TrangThaiThanhToan.DA_THANH_TOAN)
                    .build());
        }
        entityManager.flush();

        // 1. /admin/lop-hoc phân trang size=3
        mockMvc.perform(get("/admin/lop-hoc").param("page", "0").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/classes"))
                .andExpect(model().attribute("danhSachLopHoc", hasSize(3)))
                .andExpect(model().attribute("currentPage", 0))
                .andExpect(model().attribute("pageSize", 3));

        // 2. /admin/lop-hoc clamp tham số biên âm/quá lớn
        mockMvc.perform(get("/admin/lop-hoc").param("page", "-5").param("size", "999"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("currentPage", 0))
                .andExpect(model().attribute("pageSize", 100));

        // 3. /admin/tai-chinh/dong-tien phân trang size=4
        mockMvc.perform(get("/admin/tai-chinh/dong-tien").param("page", "0").param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/transactions"))
                .andExpect(model().attribute("danhSachDongTien", hasSize(4)))
                .andExpect(model().attribute("currentPage", 0))
                .andExpect(model().attribute("pageSize", 4));

        // 4. API /api/admin/tai-chinh/dong-tien hỗ trợ phân trang tùy chọn và vẫn giữ tương thích ngược
        mockMvc.perform(get("/api/admin/tai-chinh/dong-tien").param("page", "0").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.length()").value(lessThanOrEqualTo(3)));

        mockMvc.perform(get("/api/admin/tai-chinh/dong-tien").param("keyword", "PG-" + tag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.length()").value(7));
    }
}
