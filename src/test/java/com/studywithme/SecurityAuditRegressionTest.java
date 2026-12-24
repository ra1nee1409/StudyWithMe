package com.studywithme;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studywithme.dto.request.DangKyGiangVienRequest;
import com.studywithme.dto.request.DangKyRequest;
import com.studywithme.dto.cart.CheckoutRequest;
import com.studywithme.dto.tutor.DatCaHoc1k1Request;
import com.studywithme.dto.user.CapNhatHoSoRequest;
import com.studywithme.dto.user.DoiMatKhauRequest;
import com.studywithme.entity.ChiTietDonHang;
import com.studywithme.entity.ChungChiGiangVien;
import com.studywithme.entity.DangKyLopHoc;
import com.studywithme.entity.DanhMuc;
import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.DonHang;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.LichDayGiaSu;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.VaiTro;
import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import com.studywithme.entity.enums.admin.TrangThaiXacThuc;
import com.studywithme.entity.enums.giaovien.LoaiChungChi;
import com.studywithme.entity.enums.giaovien.ThuTrongTuan;
import com.studywithme.entity.enums.admin.TrangThaiKhoaHoc;
import com.studywithme.entity.enums.giaovien.TrangThaiLichDay;
import com.studywithme.entity.enums.giaovien.TrangThaiLopHoc;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.entity.enums.hocvien.TrangThaiThamGiaLop;
import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import com.studywithme.entity.enums.shared.PhuongThucThanhToan;
import com.studywithme.entity.enums.shared.TrangThaiNguoiDung;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import com.studywithme.entity.enums.shared.VaiTroName;
import com.studywithme.repository.ChiTietDonHangRepository;
import com.studywithme.repository.ChungChiGiangVienRepository;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.DanhMucRepository;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.DonHangRepository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.KhoaHocRepository;
import com.studywithme.repository.LichDayGiaSuRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.repository.VaiTroRepository;
import com.studywithme.repository.YeuCauRutTienRepository;
import com.studywithme.security.JwtTokenProvider;
import com.studywithme.security.UserPrincipal;
import com.studywithme.service.AuthService;
import com.studywithme.service.DatLich1k1Service;
import com.studywithme.service.FileStorageService;
import com.studywithme.service.ForgotPasswordService;
import com.studywithme.service.GiangVienKycService;
import com.studywithme.service.PayOsService;
import com.studywithme.service.PaymentService;
import com.studywithme.service.ProfileService;
import com.studywithme.service.impl.PayOsServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.mail.username=", "spring.mail.password="})
@AutoConfigureMockMvc
@Transactional
class SecurityAuditRegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DatLich1k1Service datLich1k1Service;

    @Autowired
    private DatLich1k1Repository datLich1k1Repository;

    @Autowired
    private NguoiDungRepository nguoiDungRepository;

    @Autowired
    private HoSoGiangVienRepository hoSoGiangVienRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private ProfileService profileService;

    @Autowired
    private GiangVienKycService giangVienKycService;

    @Autowired
    private ChungChiGiangVienRepository chungChiGiangVienRepository;

    @Autowired
    private LichDayGiaSuRepository lichDayGiaSuRepository;

    @Autowired
    private PayOsService payOsService;

    @Autowired
    private DonHangRepository donHangRepository;

    @Autowired
    private ChiTietDonHangRepository chiTietDonHangRepository;

    @Autowired
    private LopHocTrucTuyenRepository lopHocTrucTuyenRepository;

    @Autowired
    private DangKyLopHocRepository dangKyLopHocRepository;

    @Autowired
    private DanhMucRepository danhMucRepository;

    @Autowired
    private YeuCauRutTienRepository yeuCauRutTienRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private AuthService authService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Autowired
    private KhoaHocRepository khoaHocRepository;

    @Autowired
    private jakarta.validation.Validator validator;

    @Autowired
    private ForgotPasswordService forgotPasswordService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Audit #1: Chặn giả mạo orderCode khác trên callback PayOS 1-1")
    void payosCallback1k1RejectsMismatchedOrderCode() throws Exception {
        NguoiDung student = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên Audit")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_tut_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư Audit")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        long realOrderCode = PayOsServiceImpl.nextOrderCode();
        long spoofedOrderCode = PayOsServiceImpl.nextOrderCode();
        assertThat(spoofedOrderCode).isGreaterThan(realOrderCode);

        DatLich1k1 caHoc = datLich1k1Repository.save(DatLich1k1.builder()
                .maDatLich("DL1K1-SEC-" + realOrderCode)
                .hocVien(student)
                .giangVien(gv)
                .thoiGianBatDau(LocalDateTime.now().plusDays(2))
                .thoiGianKetThuc(LocalDateTime.now().plusDays(2).plusHours(2))
                .hocPhiCaHoc(BigDecimal.valueOf(200000))
                .trangThai(TrangThaiDatLich.CHO_THANH_TOAN)
                .orderCodePayos(realOrderCode)
                .build());

        mockMvc.perform(get("/payment/payos-callback")
                        .param("type", "1k1")
                        .param("bookingId", caHoc.getId().toString())
                        .param("orderCode", String.valueOf(spoofedOrderCode))
                        .with(user(student.getEmail()).roles("HOC_VIEN")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/ca-hoc"))
                .andExpect(flash().attributeExists("errorMessage"));

        DatLich1k1 reloaded = datLich1k1Repository.findById(caHoc.getId()).orElseThrow();
        assertThat(reloaded.getTrangThai()).isEqualTo(TrangThaiDatLich.CHO_THANH_TOAN);
    }

    @Test
    @DisplayName("Audit #3: Chặn xóa chéo file upload ngoài thư mục được phép")
    void fileStorageRejectsCrossFolderDeletion() throws Exception {
        Path bannerDir = fileStorageService.getRootDir().resolve(FileStorageService.FOLDER_BANNERS);
        Files.createDirectories(bannerDir);
        Path dummyBanner = bannerDir.resolve("audit-guard-" + UUID.randomUUID() + ".png");
        Files.writeString(dummyBanner, "dummy");
        try {
            boolean deleted = fileStorageService.xoaTepCuTrongThuMuc(
                    "/uploads/banners/" + dummyBanner.getFileName(),
                    FileStorageService.FOLDER_AVATARS);
            assertThat(deleted).isFalse();
            assertThat(Files.exists(dummyBanner)).isTrue();
        } finally {
            Files.deleteIfExists(dummyBanner);
        }
    }

    @Test
    @DisplayName("Audit #4: Chặn đặt ca học 1-1 học phí 0đ hoặc thời lượng dưới 30 phút")
    void bookingRejectsZeroFeeAndShortDuration() {
        NguoiDung student = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_fee_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên Fee")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_fee_tut_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư Fee")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        DatCaHoc1k1Request zeroFeeReq = DatCaHoc1k1Request.builder()
                .giangVienId(gv.getId())
                .thoiGianBatDau(LocalDateTime.now().plusDays(2))
                .thoiGianKetThuc(LocalDateTime.now().plusDays(2).plusHours(1))
                .hocPhiCaHoc(BigDecimal.ZERO)
                .build();
        assertThrows(IllegalArgumentException.class,
                () -> datLich1k1Service.taoYeuCauDatLich(student.getId(), zeroFeeReq));

        DatCaHoc1k1Request shortReq = DatCaHoc1k1Request.builder()
                .giangVienId(gv.getId())
                .thoiGianBatDau(LocalDateTime.now().plusDays(2))
                .thoiGianKetThuc(LocalDateTime.now().plusDays(2).plusMinutes(10))
                .hocPhiCaHoc(BigDecimal.valueOf(100000))
                .build();
        assertThrows(IllegalArgumentException.class,
                () -> datLich1k1Service.taoYeuCauDatLich(student.getId(), shortReq));
    }

    @Test
    @DisplayName("Audit #5: Chặn đặt gia sư chưa duyệt, chặn ép giá 0.5đ/1đ & dưới biểu phí tối thiểu của gia sư")
    void bookingRejectsUnapprovedTutorAndPriceTampering() {
        NguoiDung student = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_price_stu_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên Price")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        NguoiDung pendingTutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_pend_tut_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư Chờ Duyệt")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien pendingGv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(pendingTutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.CHO_DUYET)
                .build());

        assertThrows(IllegalArgumentException.class, () -> datLich1k1Service.taoYeuCauDatLich(
                student.getId(),
                DatCaHoc1k1Request.builder()
                        .giangVienId(pendingGv.getId())
                        .thoiGianBatDau(LocalDateTime.now().plusDays(2))
                        .thoiGianKetThuc(LocalDateTime.now().plusDays(2).plusHours(1))
                        .hocPhiCaHoc(BigDecimal.valueOf(50000))
                        .build()));

        pendingGv.setTrangThaiDuyet(TrangThaiGiangVien.DA_DUYET);
        hoSoGiangVienRepository.save(pendingGv);
        lichDayGiaSuRepository.save(LichDayGiaSu.builder()
                .giangVien(pendingGv)
                .thuTrongTuan(ThuTrongTuan.THU_HAI)
                .gioBatDau(LocalTime.of(18, 0))
                .gioKetThuc(LocalTime.of(20, 0))
                .hocPhiMoiGio(BigDecimal.valueOf(50000))
                .trangThai(TrangThaiLichDay.CON_TRONG)
                .build());

        // Chặn 0.50đ / 1đ
        assertThrows(IllegalArgumentException.class, () -> datLich1k1Service.taoYeuCauDatLich(
                student.getId(),
                DatCaHoc1k1Request.builder()
                        .giangVienId(pendingGv.getId())
                        .thoiGianBatDau(LocalDateTime.now().plusDays(2))
                        .thoiGianKetThuc(LocalDateTime.now().plusDays(2).plusHours(1))
                        .hocPhiCaHoc(new BigDecimal("0.50"))
                        .build()));

        // Chặn ép giá thấp hơn biểu phí tối thiểu của gia sư (50.000đ/giờ) khi bỏ trống lichDayId
        assertThrows(IllegalArgumentException.class, () -> datLich1k1Service.taoYeuCauDatLich(
                student.getId(),
                DatCaHoc1k1Request.builder()
                        .giangVienId(pendingGv.getId())
                        .thoiGianBatDau(LocalDateTime.now().plusDays(2))
                        .thoiGianKetThuc(LocalDateTime.now().plusDays(2).plusHours(1))
                        .hocPhiCaHoc(BigDecimal.valueOf(5000))
                        .build()));
    }

    @Test
    @DisplayName("Audit #6: Chặn IDOR gán/xóa avatar người khác và gán trộm tệp /uploads/cv của gia sư khác")
    void blocksCrossAccountAvatarAndCvHijack() {
        String victimAvatar = "/uploads/avatars/victim-" + UUID.randomUUID() + ".jpg";
        NguoiDung victim = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_vic_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Nạn nhân")
                .anhDaiDien(victimAvatar)
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien victimGv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(victim)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());
        String victimCv = "/uploads/cv/secret-" + UUID.randomUUID() + ".pdf";
        chungChiGiangVienRepository.save(ChungChiGiangVien.builder()
                .giangVien(victimGv)
                .loaiChungChi(LoaiChungChi.BANG_DAI_HOC)
                .tenChungChi("Bằng ĐH")
                .linkAnhChungChi(victimCv)
                .trangThaiXacThuc(TrangThaiXacThuc.DA_XAC_THUC)
                .lyDoTuChoi("Ghi chú nội bộ admin")
                .build());

        NguoiDung attacker = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_atk_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Kẻ tấn công")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        assertThrows(IllegalArgumentException.class, () -> profileService.capNhatThongTin(
                attacker.getEmail(),
                CapNhatHoSoRequest.builder().hoTen("Kẻ tấn công").anhDaiDien(victimAvatar).build()));

        assertThrows(IllegalArgumentException.class, () -> giangVienKycService.nopHoSoGiangVien(
                attacker.getEmail(),
                DangKyGiangVienRequest.builder()
                        .tieuDeChuyenMon("Toán")
                        .gioiThieuBanThan("Giới thiệu đủ dài để qua kiểm tra hợp lệ của hồ sơ giảng viên.")
                        .tenChungChi("CV giả")
                        .linkAnhChungChi(victimCv)
                        .build(),
                null));
    }

    @Test
    @DisplayName("Audit #7: Chặn tạo link PayOS 1-1 trước khi gia sư duyệt & tự động hoàn tiền ví khi lớp hết chỗ lúc kích hoạt")
    void blocksUnaccepted1k1PayOsAndRefundsOverbookedClass() {
        NguoiDung student1 = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_s1_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên 1")
                .soDuVi(BigDecimal.ZERO)
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        NguoiDung student2 = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_s2_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Học viên 2")
                .soDuVi(BigDecimal.ZERO)
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("sec_t7_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn")
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư 7")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        DatLich1k1 unaccepted = datLich1k1Service.taoYeuCauDatLich(student1.getId(), DatCaHoc1k1Request.builder()
                .giangVienId(gv.getId())
                .thoiGianBatDau(LocalDateTime.now().plusDays(3))
                .thoiGianKetThuc(LocalDateTime.now().plusDays(3).plusHours(1))
                .hocPhiCaHoc(BigDecimal.valueOf(30000))
                .build());
        assertThrows(IllegalArgumentException.class,
                () -> datLich1k1Service.taoLinkThanhToanPayOs(student1.getId(), unaccepted.getId(), "http://localhost:8080"));

        // Lớp sĩ số tối đa = 1, học viên 1 đã vào lớp -> đơn hàng học viên 2 thanh toán sau phải được hoàn tiền vào ví
        DanhMuc dm = danhMucRepository.findAll().stream().findFirst().orElseThrow();
        LopHocTrucTuyen lop = lopHocTrucTuyenRepository.save(LopHocTrucTuyen.builder()
                .giangVien(gv)
                .danhMuc(dm)
                .tieuDeLop("Lớp 1 chỗ " + UUID.randomUUID().toString().substring(0, 5))
                .siSoToiDa(1)
                .hocPhiMoiHocVien(BigDecimal.valueOf(40000))
                .trangThai(TrangThaiLopHoc.DANG_MO_DANG_KY)
                .build());
        dangKyLopHocRepository.save(DangKyLopHoc.builder()
                .hocVien(student1)
                .lopHoc(lop)
                .trangThaiThamGia(TrangThaiThamGiaLop.DA_XAC_NHAN)
                .build());

        long oc = PayOsServiceImpl.nextOrderCode();
        DonHang dh2 = donHangRepository.save(DonHang.builder()
                .maDonHang("SWM-FULL-" + oc)
                .nguoiDung(student2)
                .tongTienThanhToan(BigDecimal.valueOf(40000))
                .phuongThucThanhToan(PhuongThucThanhToan.PAYOS)
                .trangThaiThanhToan(TrangThaiThanhToan.CHO_THANH_TOAN)
                .orderCodePayos(oc)
                .build());
        chiTietDonHangRepository.save(ChiTietDonHang.builder()
                .donHang(dh2)
                .loaiSanPham(LoaiSanPhamDonHang.LOP_HOC_GIA_SU)
                .sanPhamId(lop.getId())
                .donGia(BigDecimal.valueOf(40000))
                .build());

        assertThat(payOsService.kichHoatDonHang(oc, "REF-" + oc, 40000L)).isTrue();
        assertThat(dangKyLopHocRepository.countByLopHocId(lop.getId())).isEqualTo(1L);
        NguoiDung s2After = nguoiDungRepository.findById(student2.getId()).orElseThrow();
        assertThat(s2After.getSoDuVi()).isEqualByComparingTo(BigDecimal.valueOf(40000));
    }

    @Test
    @DisplayName("Audit #8: Chặn tự xóa tài khoản khi còn số dư ví, thu hồi JWT sau đổi mật khẩu & ẩn lyDoTuChoi công khai")
    void guardsSelfDeleteRevokesJwtAndHidesInternalNotes() throws Exception {
        String email = "sec_jwt_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn";
        NguoiDung user = nguoiDungRepository.save(NguoiDung.builder()
                .email(email)
                .matKhau(passwordEncoder.encode("OldPass@123"))
                .hoTen("Học viên JWT")
                .soDuVi(BigDecimal.valueOf(50000))
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());

        // Chặn tự xóa khi ví còn tiền
        assertThrows(IllegalStateException.class,
                () -> profileService.xoaTaiKhoanCuaToi(email, "OldPass@123"));

        // Chặn đổi mật khẩu quá 32 ký tự để khớp giới hạn đăng nhập, tránh tự khóa tài khoản
        assertThrows(IllegalArgumentException.class, () -> profileService.doiMatKhau(email, DoiMatKhauRequest.builder()
                .matKhauHienTai("OldPass@123")
                .matKhauMoi("p".repeat(33))
                .xacNhanMatKhau("p".repeat(33))
                .build()));

        // JWT cũ bị vô hiệu hóa ngay sau khi đổi mật khẩu hợp lệ (<= 32 ký tự)
        String oldJwt = jwtTokenProvider.generateTokenFromUserPrincipal(UserPrincipal.create(user));
        assertThat(jwtTokenProvider.matchesPasswordFingerprint(oldJwt, user.getMatKhau())).isTrue();

        String newPass = "NewSecurePass@StudyWithMe2026"; // 29 chars (<= 32)
        profileService.doiMatKhau(email, DoiMatKhauRequest.builder()
                .matKhauHienTai("OldPass@123")
                .matKhauMoi(newPass)
                .xacNhanMatKhau(newPass)
                .build());
        NguoiDung updated = nguoiDungRepository.findById(user.getId()).orElseThrow();
        assertThat(jwtTokenProvider.matchesPasswordFingerprint(oldJwt, updated.getMatKhau())).isFalse();

        // Logout thu hồi token ngay lập tức
        String newJwt = jwtTokenProvider.generateTokenFromUserPrincipal(UserPrincipal.create(updated));
        assertThat(jwtTokenProvider.validateToken(newJwt)).isTrue();
        jwtTokenProvider.revokeToken(newJwt);
        assertThat(jwtTokenProvider.validateToken(newJwt)).isFalse();

        // lyDoTuChoi không bị serialize ra JSON công khai
        ChungChiGiangVien cc = ChungChiGiangVien.builder()
                .tenChungChi("IELTS 8.0")
                .lyDoTuChoi("Ghi chú nội bộ mật")
                .build();
        String json = objectMapper.writeValueAsString(cc);
        assertThat(json).doesNotContain("lyDoTuChoi").doesNotContain("Ghi chú nội bộ mật");
    }

    @Test
    @DisplayName("Audit #9: API thật của Giảng viên — gửi yêu cầu rút tiền trừ số dư & tạo lớp học trực tuyến lưu DB")
    void tutorRealWithdrawalAndCreateClassApisPersistToDb() throws Exception {
        String tutorEmail = "sec_ops_" + UUID.randomUUID().toString().substring(0, 8) + "@test.vn";
        NguoiDung tutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email(tutorEmail)
                .matKhau(passwordEncoder.encode("123456"))
                .hoTen("Gia sư Ops")
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien gv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(tutorUser)
                .soDuVi(BigDecimal.valueOf(100000))
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());

        // 1. Gửi lệnh rút tiền 40.000đ -> tạo YeuCauRutTien & giữ số dư còn 60.000đ
        mockMvc.perform(post("/api/giang-vien/vi-tien/rut-tien")
                        .with(user(tutorEmail).authorities(() -> "ROLE_GIANG_VIEN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "tenNganHang", "Vietcombank",
                                "soTaiKhoan", "1029384756",
                                "tenChuTaiKhoan", "GIA SU OPS",
                                "soTienRut", 40000
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.soTienRut").value(40000));

        HoSoGiangVien gvAfter = hoSoGiangVienRepository.findById(gv.getId()).orElseThrow();
        assertThat(gvAfter.getSoDuVi()).isEqualByComparingTo(BigDecimal.valueOf(60000));
        assertThat(yeuCauRutTienRepository.findByGiangVienIdOrderByNgayTaoDesc(gv.getId())).hasSize(1);

        // 2. Tạo lớp học trực tuyến thật -> lưu DB
        DanhMuc dm = danhMucRepository.findAll().stream().findFirst().orElseThrow();
        mockMvc.perform(post("/api/giang-vien/lop-hoc")
                        .with(user(tutorEmail).authorities(() -> "ROLE_GIANG_VIEN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "tieuDeLop", "Lớp Toán 12 Nâng Cao Test",
                                "danhMucId", dm.getId(),
                                "hocPhiMoiHocVien", 35000,
                                "siSoToiDa", 10,
                                "lichHocTrongTuan", "T2 - T6 (19:30 - 21:00)",
                                "linkPhongHoc", "https://meet.google.com/abc-defg-hij"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thanhCong").value(true))
                .andExpect(jsonPath("$.duLieu.tieuDeLop").value("Lớp Toán 12 Nâng Cao Test"));

        assertThat(lopHocTrucTuyenRepository.findByGiangVienId(gv.getId())).hasSize(1);
    }

    @Test
    @DisplayName("Audit #10: Chặn mật khẩu > 32 ký tự ở đăng ký/đổi mật khẩu, kiểm tra giới hạn hồ sơ & chặn giảng viên mua mọi khóa học")
    void enforcesPasswordFieldLimitsAndBlocksTutorFromBuyingAnyCourse() {
        // 1. Đăng ký chặn mật khẩu 60 ký tự ("123" x 20), SĐT sai định dạng, họ tên > 50 ký tự
        String unique = UUID.randomUUID().toString().substring(0, 8);
        assertThrows(IllegalArgumentException.class, () -> authService.dangKy(DangKyRequest.builder()
                .hoTen("Test Limit")
                .email("limit_pw_" + unique + "@test.vn")
                .matKhau("123".repeat(20))
                .soDienThoai("0912345678")
                .build()));
        assertThrows(IllegalArgumentException.class, () -> authService.dangKy(DangKyRequest.builder()
                .hoTen("Test Limit")
                .email("limit_phone_" + unique + "@test.vn")
                .matKhau("123123")
                .soDienThoai("09123")
                .build()));
        assertThrows(IllegalArgumentException.class, () -> authService.dangKy(DangKyRequest.builder()
                .hoTen("A".repeat(51))
                .email("limit_name_" + unique + "@test.vn")
                .matKhau("123123")
                .soDienThoai("0912345678")
                .build()));

        // 2. Bean validation DoiMatKhauRequest chặn mật khẩu > 32 ký tự
        DoiMatKhauRequest tooLongPw = DoiMatKhauRequest.builder()
                .matKhauHienTai("123123")
                .matKhauMoi("p".repeat(33))
                .xacNhanMatKhau("p".repeat(33))
                .build();
        assertThat(validator.validate(tooLongPw)).isNotEmpty();

        // 3. Chặn giảng viên mua mọi khóa học (kể cả khóa của giảng viên khác)
        VaiTro tutorRole = vaiTroRepository.findByTenVaiTro(VaiTroName.ROLE_GIANG_VIEN)
                .orElseGet(() -> vaiTroRepository.save(VaiTro.builder().tenVaiTro(VaiTroName.ROLE_GIANG_VIEN).build()));
        NguoiDung buyerTutor = nguoiDungRepository.save(NguoiDung.builder()
                .email("buyer_tut_" + unique + "@test.vn")
                .matKhau(passwordEncoder.encode("123123"))
                .hoTen("Giảng viên Mua")
                .danhSachVaiTro(Set.of(tutorRole))
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        NguoiDung sellerTutorUser = nguoiDungRepository.save(NguoiDung.builder()
                .email("seller_tut_" + unique + "@test.vn")
                .matKhau(passwordEncoder.encode("123123"))
                .hoTen("Giảng viên Bán")
                .danhSachVaiTro(Set.of(tutorRole))
                .trangThai(TrangThaiNguoiDung.HOAT_DONG)
                .build());
        HoSoGiangVien sellerGv = hoSoGiangVienRepository.save(HoSoGiangVien.builder()
                .nguoiDung(sellerTutorUser)
                .soDuVi(BigDecimal.ZERO)
                .trangThaiDuyet(TrangThaiGiangVien.DA_DUYET)
                .build());
        DanhMuc dm = danhMucRepository.findAll().stream().findFirst().orElseThrow();
        KhoaHoc courseOfOther = khoaHocRepository.save(KhoaHoc.builder()
                .giangVien(sellerGv)
                .danhMuc(dm)
                .tieuDe("Khóa học người khác " + unique)
                .duongDanSlug("khoa-hoc-nguoi-khac-" + unique)
                .giaGoc(BigDecimal.valueOf(30000))
                .trangThai(TrangThaiKhoaHoc.DA_XUAT_BAN)
                .build());

        CheckoutRequest checkoutReq = new CheckoutRequest();
        checkoutReq.setCourseIds(List.of(courseOfOther.getId()));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> paymentService.taoDonHangVaLayUrlPayOs(checkoutReq, buyerTutor, "http://localhost:8080"));
        assertThat(ex.getMessage()).contains("giảng viên");
    }

    @Test
    @DisplayName("Audit #11: Quên mật khẩu báo lỗi rõ khi chưa cấu hình SMTP, chặn OTP sai định dạng & chặn mật khẩu mới > 32 ký tự")
    void forgotPasswordValidatesSmtpOtpAndPasswordLength() {
        assertThrows(IllegalStateException.class,
                () -> forgotPasswordService.guiMaOtp("forgot_test@example.com"));
        assertThrows(IllegalArgumentException.class,
                () -> forgotPasswordService.datLaiMatKhau("forgot_test@example.com", "12a456", "123123", "123123"));
        assertThrows(IllegalArgumentException.class,
                () -> forgotPasswordService.datLaiMatKhau("forgot_test@example.com", "123456", "p".repeat(33), "p".repeat(33)));
        assertThrows(IllegalArgumentException.class,
                () -> forgotPasswordService.datLaiMatKhau("forgot_test@example.com", "123456", "123123", "654321"));
    }
}
