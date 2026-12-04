package com.studywithme;

import com.studywithme.dto.tutor.DatCaHoc1k1Request;
import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.entity.enums.shared.TrangThaiNguoiDung;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.service.DatLich1k1Service;
import com.studywithme.service.FileStorageService;
import com.studywithme.service.impl.PayOsServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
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
}
