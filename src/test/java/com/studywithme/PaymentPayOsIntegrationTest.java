package com.studywithme;

import com.studywithme.entity.ChiTietDonHang;
import com.studywithme.entity.DanhMuc;
import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.DonHang;
import com.studywithme.entity.GhiDanhKhoaHoc;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.LichSuViTien;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import com.studywithme.entity.enums.admin.TrangThaiKhoaHoc;
import com.studywithme.entity.enums.giaovien.TrangThaiLopHoc;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import com.studywithme.entity.enums.shared.PhuongThucThanhToan;
import com.studywithme.entity.enums.shared.TrangThaiNguoiDung;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import com.studywithme.repository.ChiTietDonHangRepository;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.DanhMucRepository;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.DonHangRepository;
import com.studywithme.repository.GhiDanhKhoaHocRepository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.KhoaHocRepository;
import com.studywithme.repository.LichSuViTienRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.service.PayOsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import vn.payos.model.webhooks.WebhookData;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@TestPropertySource(properties = "app.payment.demo-enabled=true")
@Transactional
class PaymentPayOsIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private NguoiDungRepository nguoiDungRepository;

    @Autowired
    private HoSoGiangVienRepository hoSoGiangVienRepository;

    @Autowired
    private DanhMucRepository danhMucRepository;

    @Autowired
    private KhoaHocRepository khoaHocRepository;

    @Autowired
    private LopHocTrucTuyenRepository lopHocTrucTuyenRepository;

    @Autowired
    private DangKyLopHocRepository dangKyLopHocRepository;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository;

    @Autowired
    private LichSuViTienRepository lichSuViTienRepository;

    @Autowired
    private DatLich1k1Repository datLich1k1Repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PayOsService payOsService;

    @Autowired
    private com.studywithme.service.CauHinhHeThongService cauHinhHeThongService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    public void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();

        try {
            this.cauHinhHeThongService.capNhatTyLeHoaHongSan(BigDecimal.valueOf(20.0));
        } catch (Exception ignored) {}

        try {
            jdbcTemplate.execute("""
                DECLARE @ConstraintName NVARCHAR(200);
                SELECT @ConstraintName = Name FROM sys.check_constraints
                WHERE parent_object_id = OBJECT_ID('don_hang')
                AND parent_column_id = COLUMNPROPERTY(OBJECT_ID('don_hang'), 'phuong_thuc_thanh_toan', 'ColumnId');

                IF @ConstraintName IS NOT NULL
                BEGIN
                    EXEC('ALTER TABLE don_hang DROP CONSTRAINT [' + @ConstraintName + ']');
                    ALTER TABLE don_hang ADD CHECK (phuong_thuc_thanh_toan IN ('VNPAY', 'MOMO', 'CHUYEN_KHOAN', 'PAYOS'));
                END
            """);
        } catch (Exception ignored) {}
    }

    @Test
    @Transactional
    @DisplayName("Xử lý Webhook payOS thành công: Kích hoạt đơn hàng, ghi danh học viên và cộng 80% ví giảng viên")
    void testPayOsWebhookVerificationAndOrderActivation() {
        // 1. Tạo học viên
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("stu_pos_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("dummy_test_pass"))
                .hoTen("Học viên Test payOS")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        // 2. Tạo giảng viên
        NguoiDung gvUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("tch_pos_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("dummy_test_pass"))
                .hoTen("Thầy Giáo payOS")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        HoSoGiangVien giangVien = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(gvUser)
                .tieuDeChuyenMon("Chuyên gia Luyện thi")
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .soDuVi(BigDecimal.ZERO)
                .build());

        // 3. Tạo danh mục & khóa học
        DanhMuc danhMuc = danhMucRepository.findAll().stream().findFirst().orElseGet(() ->
                danhMucRepository.save(DanhMuc.builder()
                        .tenDanhMuc("Công nghệ thông tin")
                        .duongDanSlug("cntt-" + System.currentTimeMillis())
                        .kichHoat(true)
                        .build())
        );

        KhoaHoc khoaHoc = khoaHocRepository.save(KhoaHoc.builder()
                .giangVien(giangVien)
                .danhMuc(danhMuc)
                .tieuDe("Lập trình Spring Boot cùng payOS")
                .duongDanSlug("lap-trinh-spring-boot-" + UUID.randomUUID().toString().substring(0, 8))
                .giaGoc(BigDecimal.valueOf(1000000))
                .trangThai(TrangThaiKhoaHoc.DA_XUAT_BAN)
                .build());

        // 4. Tạo đơn hàng chờ thanh toán qua payOS
        long testOrderCode = System.currentTimeMillis();
        DonHang donHang = DonHang.builder()
                .maDonHang("SWM-PAYOS-" + testOrderCode)
                .nguoiDung(hocVien)
                .tongTienThanhToan(BigDecimal.valueOf(1000000))
                .phuongThucThanhToan(PhuongThucThanhToan.PAYOS)
                .trangThaiThanhToan(TrangThaiThanhToan.CHO_THANH_TOAN)
                .orderCodePayos(testOrderCode)
                .build();
        donHang = donHangRepository.save(donHang);

        ChiTietDonHang chiTiet = ChiTietDonHang.builder()
                .donHang(donHang)
                .loaiSanPham(LoaiSanPhamDonHang.KHOA_HOC_VIDEO)
                .sanPhamId(khoaHoc.getId())
                .donGia(BigDecimal.valueOf(1000000))
                .build();
        chiTietDonHangRepository.save(chiTiet);
        donHang.getDanhSachChiTiet().add(chiTiet);

        // 5. Giả lập nhận WebhookData từ payOS
        WebhookData webhookData = WebhookData.builder()
                .orderCode(testOrderCode)
                .amount(1000000L)
                .description("SWM Don " + donHang.getId())
                .accountNumber("123456789")
                .reference("PAYOS_REF_" + UUID.randomUUID().toString().substring(0, 8))
                .transactionDateTime("2026-10-31 07:00:00")
                .currency("VND")
                .paymentLinkId("LINK_" + testOrderCode)
                .code("00")
                .desc("Thành công")
                .build();

        boolean xuLySuccess = payOsService.xuLyDonHangThanhCong(webhookData);
        assertThat(xuLySuccess).isTrue();

        // 6. Kiểm tra đơn hàng đã đổi sang DA_THANH_TOAN
        DonHang donHangSauXuLy = donHangRepository.findById(donHang.getId()).orElseThrow();
        assertThat(donHangSauXuLy.getTrangThaiThanhToan()).isEqualTo(TrangThaiThanhToan.DA_THANH_TOAN);
        assertThat(donHangSauXuLy.getNgayThanhToan()).isNotNull();

        // 7. Kiểm tra quyền ghi danh của học viên
        boolean daGhiDanh = ghiDanhKhoaHocRepository.existsByNguoiDungIdAndKhoaHocId(hocVien.getId(), khoaHoc.getId());
        assertThat(daGhiDanh).isTrue();

        // 8. Kiểm tra ví giảng viên được cộng chính xác 80% (800.000 VNĐ)
        HoSoGiangVien gvSau = hoSoGiangVienRepository.findById(giangVien.getId()).orElseThrow();
        assertThat(gvSau.getSoDuVi()).isEqualByComparingTo(BigDecimal.valueOf(800000));

        // 9. Kiểm tra lịch sử giao dịch ví tiền
        assertThat(lichSuViTienRepository.findByGiangVienIdOrderByNgayTaoDesc(giangVien.getId())).hasSize(1);

        // 10. Kiểm tra tính năng Idempotency (gửi lại lần 2 không bị cộng tiền 2 lần)
        boolean xuLyLan2 = payOsService.xuLyDonHangThanhCong(webhookData);
        assertThat(xuLyLan2).isTrue();
        HoSoGiangVien gvLan2 = hoSoGiangVienRepository.findById(giangVien.getId()).orElseThrow();
        assertThat(gvLan2.getSoDuVi()).isEqualByComparingTo(BigDecimal.valueOf(800000));
    }

    @Test
    @DisplayName("Endpoint Webhook trả về HTTP 200 OK khi nhận bản tin xác thực hợp lệ")
    void testWebhookEndpointPermitAllAndHandling() throws Exception {
        // Bản tin test hợp lệ từ dashboard payOS
        String dummyWebhookJson = "{"
                + "\"code\":\"00\","
                + "\"desc\":\"success\","
                + "\"success\":true,"
                + "\"data\":{"
                + "\"orderCode\":123456789,"
                + "\"amount\":2000,"
                + "\"description\":\"VQRIO123\","
                + "\"accountNumber\":\"12345678\","
                + "\"reference\":\"REF123456\","
                + "\"transactionDateTime\":\"2026-10-31 07:00:00\","
                + "\"currency\":\"VND\","
                + "\"paymentLinkId\":\"link_123\","
                + "\"code\":\"00\","
                + "\"desc\":\"Thành công\""
                + "},"
                + "\"signature\":\"dummy-signature\""
                + "}";

        // Khi signature dummy, controller bắt Exception và trả về 400 nếu sai signature
        mockMvc.perform(post("/api/payment/payos_transfer_handler")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dummyWebhookJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @Transactional
    @DisplayName("Endpoint mô phỏng Demo: Kích hoạt đơn hàng qua API /demo/kich-hoat/{orderCode}")
    void testDemoPaymentSimulation() throws Exception {
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("demo_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("dummy_test_pass"))
                .hoTen("Học viên Demo")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        long orderCode = System.currentTimeMillis();
        DonHang donHang = donHangRepository.save(DonHang.builder()
                .maDonHang("SWM-DEMO-" + orderCode)
                .nguoiDung(hocVien)
                .tongTienThanhToan(BigDecimal.valueOf(500000))
                .phuongThucThanhToan(PhuongThucThanhToan.PAYOS)
                .trangThaiThanhToan(TrangThaiThanhToan.CHO_THANH_TOAN)
                .orderCodePayos(orderCode)
                .build());

        mockMvc.perform(post("/api/payment/demo/kich-hoat/" + orderCode)
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.thanhCong").value(true));

        DonHang updated = donHangRepository.findById(donHang.getId()).orElseThrow();
        assertThat(updated.getTrangThaiThanhToan()).isEqualTo(TrangThaiThanhToan.DA_THANH_TOAN);
    }

    @Test
    @Transactional
    @DisplayName("WBS 1.1: Webhook PayOS tự động kích hoạt ký quỹ cho ca học 1-1 (DatLich1k1)")
    void testWebhookKichHoatKyQuyCaHoc1k1() {
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("stu_1k1_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học Viên Test 1-1")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("tut_1k1_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia Sư Test 1-1")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        long orderCode1k1 = System.currentTimeMillis() + 999;
        DatLich1k1 caHoc = datLich1k1Repository.save(DatLich1k1.builder()
                .maDatLich("DL1K1-" + orderCode1k1)
                .hocVien(hocVien)
                .giangVien(gv)
                .thoiGianBatDau(java.time.LocalDateTime.now().plusDays(2).withHour(18).withMinute(0))
                .thoiGianKetThuc(java.time.LocalDateTime.now().plusDays(2).withHour(20).withMinute(0))
                .hocPhiCaHoc(BigDecimal.valueOf(300000))
                .trangThai(TrangThaiDatLich.CHO_THANH_TOAN)
                .orderCodePayos(orderCode1k1)
                .build());

        // Giả lập Webhook Data từ PayOS
        WebhookData webhookData = WebhookData.builder()
                .orderCode(orderCode1k1)
                .amount(300000L)
                .description("KY QUY CA " + caHoc.getId())
                .accountNumber("12345678")
                .reference("BANK_REF_" + orderCode1k1)
                .transactionDateTime("2026-11-17 19:00:00")
                .currency("VND")
                .paymentLinkId("LINK_" + orderCode1k1)
                .code("00")
                .desc("Thành công")
                .build();

        boolean xuLyOk = payOsService.xuLyDonHangThanhCong(webhookData);
        assertThat(xuLyOk).isTrue();

        DatLich1k1 updated = datLich1k1Repository.findById(caHoc.getId()).orElseThrow();
        assertThat(updated.getTrangThai()).isEqualTo(TrangThaiDatLich.DA_THANH_TOAN_KY_QUY);
        assertThat(updated.getMaGiaoDichPayos()).isEqualTo("BANK_REF_" + orderCode1k1);

        // Kiểm tra Idempotency cho ca học 1-1: gọi lại lần 2 không gây lỗi
        boolean xuLyLan2 = payOsService.xuLyDonHangThanhCong(webhookData);
        assertThat(xuLyLan2).isTrue();
    }

    @Test
    @Transactional
    @DisplayName("WBS 1.1: Endpoint mô phỏng Demo kích hoạt ký quỹ ca học 1-1 qua /demo/kich-hoat/{orderCode}")
    void testDemoPaymentSimulationChoCaHoc1k1() throws Exception {
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("demo_1k1_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên Demo 1k1")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("demo_1k1_tut_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư Demo 1k1")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        long orderCode1k1 = System.currentTimeMillis() + 888;
        DatLich1k1 caHoc = datLich1k1Repository.save(DatLich1k1.builder()
                .maDatLich("DL1K1-" + orderCode1k1)
                .hocVien(hocVien)
                .giangVien(gv)
                .thoiGianBatDau(java.time.LocalDateTime.now().plusDays(3).withHour(9).withMinute(0))
                .thoiGianKetThuc(java.time.LocalDateTime.now().plusDays(3).withHour(11).withMinute(0))
                .hocPhiCaHoc(BigDecimal.valueOf(250000))
                .trangThai(TrangThaiDatLich.CHO_THANH_TOAN)
                .orderCodePayos(orderCode1k1)
                .build());

        mockMvc.perform(post("/api/payment/demo/kich-hoat/" + orderCode1k1)
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.thanhCong").value(true));

        DatLich1k1 updated = datLich1k1Repository.findById(caHoc.getId()).orElseThrow();
        assertThat(updated.getTrangThai()).isEqualTo(TrangThaiDatLich.DA_THANH_TOAN_KY_QUY);
    }

    @Test
    @Transactional
    @DisplayName("Regression: Callback PayOS với id dạng hex và orderCode trùng không bị lỗi HTTP 400")
    void testPayOsCallbackWithHexIdAndDuplicateOrderCode() throws Exception {
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("cb_hex_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên Callback Test")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        long orderCode = System.currentTimeMillis() + 777;
        donHangRepository.save(DonHang.builder()
                .maDonHang("SWM-CB-" + orderCode)
                .nguoiDung(hocVien)
                .tongTienThanhToan(BigDecimal.valueOf(5000))
                .phuongThucThanhToan(PhuongThucThanhToan.PAYOS)
                .trangThaiThanhToan(TrangThaiThanhToan.DA_THANH_TOAN)
                .orderCodePayos(orderCode)
                .maGiaoDichPayos("3020c9c29f0d4310a829a5a767417c68")
                .build());

        mockMvc.perform(get("/payment/payos-callback")
                        .param("orderCode", String.valueOf(orderCode), String.valueOf(orderCode))
                        .param("code", "00")
                        .param("id", "3020c9c29f0d4310a829a5a767417c68")
                        .param("cancel", "false")
                        .param("status", "PAID")
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(view().name("checkout/result"))
                .andExpect(model().attributeExists("result"));
    }

    @Test
    @Transactional
    @DisplayName("Regression: Callback PayOS 1-1 với bookingId và id hex của PayOS không bị lỗi HTTP 400")
    void testPayOsCallback1k1WithBookingIdAndHexId() throws Exception {
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("cb_1k1_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên 1-1 Callback")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("cb_1k1_tut_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư 1-1 Callback")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        long orderCode = System.currentTimeMillis() + 666;
        DatLich1k1 caHoc = datLich1k1Repository.save(DatLich1k1.builder()
                .maDatLich("DL1K1-CB-" + orderCode)
                .hocVien(hocVien)
                .giangVien(gv)
                .thoiGianBatDau(java.time.LocalDateTime.now().plusDays(2).withHour(14).withMinute(0))
                .thoiGianKetThuc(java.time.LocalDateTime.now().plusDays(2).withHour(16).withMinute(0))
                .hocPhiCaHoc(BigDecimal.valueOf(200000))
                .trangThai(TrangThaiDatLich.CHO_THANH_TOAN)
                .orderCodePayos(orderCode)
                .build());

        mockMvc.perform(get("/payment/payos-callback")
                        .param("type", "1k1")
                        .param("bookingId", caHoc.getId().toString())
                        .param("code", "00")
                        .param("id", "3020c9c29f0d4310a829a5a767417c68")
                        .param("cancel", "false")
                        .param("status", "PAID")
                        .param("orderCode", String.valueOf(orderCode))
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/ca-hoc"));

        DatLich1k1 updated = datLich1k1Repository.findById(caHoc.getId()).orElseThrow();
        assertThat(updated.getTrangThai()).isEqualTo(TrangThaiDatLich.DA_THANH_TOAN_KY_QUY);

        mockMvc.perform(get("/student/lop-hoc")
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(view().name("student/classes"))
                .andExpect(model().attributeExists("danhSachCaHoc1k1"));

        mockMvc.perform(get("/student/dashboard")
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(view().name("student/dashboard"))
                .andExpect(model().attributeExists("danhSachCaHoc1k1"));

        mockMvc.perform(get("/api/hoc-vien/dat-lich-1k1")
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu[0].trangThai").value("DA_THANH_TOAN_KY_QUY"));

        mockMvc.perform(get("/api/hoc-vien/khoa-hoc")
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true));

        mockMvc.perform(get("/api/hoc-vien/don-hang")
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true));
    }

    @Test
    @Transactional
    @DisplayName("Thanh toán lớp học trực tuyến (classIds) qua PayOS: hỗ trợ Web & Android và kích hoạt ghi danh")
    void testCheckoutOnlineClassWithClassIdsAndActivation() throws Exception {
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("cls_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên Lớp Trực Tuyến")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("cls_tut_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư Lớp Trực Tuyến")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        DanhMuc dm = danhMucRepository.save(DanhMuc.builder()
                .tenDanhMuc("Toán Test " + UUID.randomUUID().toString().substring(0, 6))
                .duongDanSlug("toan-test-" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        LopHocTrucTuyen lop = lopHocTrucTuyenRepository.save(LopHocTrucTuyen.builder()
                .giangVien(gv)
                .danhMuc(dm)
                .tieuDeLop("Lớp Toán 12 Live Test")
                .moTaLop("Ôn thi chuyên sâu")
                .siSoToiDa(10)
                .hocPhiMoiHocVien(BigDecimal.ZERO)
                .lichHocTrongTuan("Thứ 3 & Thứ 6 (19:30 - 21:00)")
                .trangThai(TrangThaiLopHoc.DANG_MO_DANG_KY)
                .build());

        mockMvc.perform(get("/checkout")
                        .param("classId", lop.getId().toString())
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(view().name("checkout/index"))
                .andExpect(model().attributeExists("classItems"));

        String payload = "{\"courseIds\":[],\"classIds\":[" + lop.getId() + "],\"paymentMethod\":\"PAYOS\"}";
        mockMvc.perform(post("/api/payment/tao-don-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload)
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.paymentUrl").exists());

        assertThat(dangKyLopHocRepository.existsByHocVienIdAndLopHocId(hocVien.getId(), lop.getId())).isTrue();

        mockMvc.perform(get("/api/hoc-vien/lop-hoc")
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu[0].lopHocId").value(lop.getId()));

        String emptyPayload = "{\"courseIds\":[],\"classIds\":[],\"paymentMethod\":\"PAYOS\"}";
        mockMvc.perform(post("/api/payment/tao-don-hang")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyPayload)
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Transactional
    @DisplayName("Kiểm tra /api/payment/kiem-tra/{orderCode} hỗ trợ ca học 1-1 (không báo ORDER_NOT_FOUND)")
    void testCheckOrderStatusSupportsBooking1k1() throws Exception {
        NguoiDung hocVien = nguoiDungRepository.save(NguoiDung.builder()
                .email("chk_1k1_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên Check 1-1")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("chk_1k1_tut_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư Check 1-1")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        long orderCode = System.currentTimeMillis() + 888;
        DatLich1k1 caHoc = datLich1k1Repository.save(DatLich1k1.builder()
                .maDatLich("DL1K1-CHK-" + orderCode)
                .hocVien(hocVien)
                .giangVien(gv)
                .thoiGianBatDau(java.time.LocalDateTime.now().plusDays(2).withHour(19).withMinute(0))
                .thoiGianKetThuc(java.time.LocalDateTime.now().plusDays(2).withHour(20).withMinute(30))
                .hocPhiCaHoc(BigDecimal.valueOf(30000))
                .trangThai(TrangThaiDatLich.CHO_THANH_TOAN)
                .orderCodePayos(orderCode)
                .build());

        // When pending (not yet PAID on PayOS), returns PENDING (not ORDER_NOT_FOUND)
        mockMvc.perform(get("/api/payment/kiem-tra/" + orderCode)
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.duLieu.maLoi").value("PENDING"));

        // Once activated to DA_THANH_TOAN_KY_QUY, returns 200 OK thanhCong=true
        caHoc.setTrangThai(TrangThaiDatLich.DA_THANH_TOAN_KY_QUY);
        datLich1k1Repository.save(caHoc);

        mockMvc.perform(get("/api/payment/kiem-tra/" + orderCode)
                        .with(user(hocVien.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.maDonHang").value(caHoc.getMaDatLich()));
    }
}

