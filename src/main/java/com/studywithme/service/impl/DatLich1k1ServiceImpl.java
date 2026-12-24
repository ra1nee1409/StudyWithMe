package com.studywithme.service.impl;

import com.studywithme.dto.tutor.CapNhatLinkMeetRequest;
import com.studywithme.dto.tutor.DatCaHoc1k1Request;
import com.studywithme.dto.tutor.DatLich1k1Dto;
import com.studywithme.dto.tutor.XacNhanCaHocRequest;
import com.studywithme.entity.DanhMuc;
import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.LichDayGiaSu;
import com.studywithme.entity.LichSuViTien;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.admin.LoaiGiaoDichVi;
import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import com.studywithme.entity.enums.giaovien.TrangThaiLichDay;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.entity.enums.shared.LoaiThongBao;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.DanhMucRepository;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.LichDayGiaSuRepository;
import com.studywithme.repository.LichSuViTienRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.service.CauHinhHeThongService;
import com.studywithme.service.DatLich1k1Service;
import com.studywithme.service.ThongBaoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.payos.PayOS;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.v2.paymentRequests.PaymentLink;
import vn.payos.model.v2.paymentRequests.PaymentLinkItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DatLich1k1ServiceImpl implements DatLich1k1Service {

    private final DatLich1k1Repository datLich1k1Repository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final DanhMucRepository danhMucRepository;
    private final LichDayGiaSuRepository lichDayGiaSuRepository;
    private final CauHinhHeThongService cauHinhHeThongService;
    private final LichSuViTienRepository lichSuViTienRepository;
    private final PayOS payOS;
    private final ThongBaoService thongBaoService;

    @Value("${app.payment.demo-enabled:false}")
    private boolean demoPaymentEnabled;

    private static final BigDecimal MIN_HOC_PHI_1K1_VND = BigDecimal.valueOf(1000);
    private static final BigDecimal DEFAULT_MIN_HOURLY_1K1_VND = BigDecimal.valueOf(30000);

    @Override
    @Transactional
    public DatLich1k1 taoYeuCauDatLich(Long hocVienId, DatCaHoc1k1Request request) {
        NguoiDung hocVien = nguoiDungRepository.findByIdForUpdate(hocVienId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy học viên ID: " + hocVienId));

        boolean isNonStudentRole = hocVien.getDanhSachVaiTro() != null
                && hocVien.getDanhSachVaiTro().stream().anyMatch(v ->
                        v.getTenVaiTro() == com.studywithme.entity.enums.shared.VaiTroName.ROLE_GIANG_VIEN
                        || v.getTenVaiTro() == com.studywithme.entity.enums.shared.VaiTroName.ROLE_QUAN_TRI);
        if (isNonStudentRole) {
            throw new IllegalArgumentException("Chỉ tài khoản học viên mới được phép đặt ca học kèm 1-1!");
        }

        HoSoGiangVien giangVien = hoSoGiangVienRepository.findByIdForUpdate(request.getGiangVienId())
                .orElseThrow(
                        () -> new ResourceNotFoundException("Không tìm thấy gia sư ID: " + request.getGiangVienId()));

        if (giangVien.getTrangThaiDuyet() != TrangThaiGiangVien.DA_DUYET) {
            throw new IllegalArgumentException("Gia sư hiện chưa được duyệt hoặc đang tạm khóa, không thể đặt lịch!");
        }

        if (giangVien.getNguoiDung() != null && giangVien.getNguoiDung().getId().equals(hocVienId)) {
            throw new IllegalArgumentException("Gia sư không thể tự đặt lịch kèm học cho chính mình!");
        }

        if (request.getThoiGianBatDau() == null || request.getThoiGianKetThuc() == null) {
            throw new IllegalArgumentException("Thời gian bắt đầu và kết thúc ca học không được để trống!");
        }

        if (!request.getThoiGianBatDau().isBefore(request.getThoiGianKetThuc())) {
            throw new IllegalArgumentException("Thời gian bắt đầu phải sớm hơn thời gian kết thúc!");
        }

        long durationMinutes = Duration.between(request.getThoiGianBatDau(), request.getThoiGianKetThuc()).toMinutes();
        if (durationMinutes < 30) {
            throw new IllegalArgumentException("Thời lượng mỗi ca học 1-1 phải từ 30 phút trở lên!");
        }

        if (request.getThoiGianBatDau().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Không thể đặt ca học ở thời điểm trong quá khứ!");
        }

        // Kiểm tra tránh trùng ca học đã có của gia sư
        boolean isConflicting = datLich1k1Repository
                .existsByGiangVienIdAndThoiGianBatDauLessThanAndThoiGianKetThucGreaterThanAndTrangThaiNot(
                        giangVien.getId(),
                        request.getThoiGianKetThuc(),
                        request.getThoiGianBatDau(),
                        TrangThaiDatLich.DA_HUY);

        if (isConflicting) {
            throw new IllegalArgumentException(
                    "Gia sư đã có ca học khác trong khung giờ này. Vui lòng chọn thời gian khác!");
        }

        boolean studentConflicting = datLich1k1Repository
                .existsByHocVienIdAndThoiGianBatDauLessThanAndThoiGianKetThucGreaterThanAndTrangThaiNot(
                        hocVienId,
                        request.getThoiGianKetThuc(),
                        request.getThoiGianBatDau(),
                        TrangThaiDatLich.DA_HUY);
        if (studentConflicting) {
            throw new IllegalArgumentException("Bạn đã có ca học khác trong khung giờ này. Vui lòng chọn thời gian khác!");
        }

        LichDayGiaSu lichDay = null;
        if (request.getLichDayId() != null) {
            lichDay = lichDayGiaSuRepository.findById(request.getLichDayId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khung giờ lịch dạy ID: " + request.getLichDayId()));
            if (lichDay.getGiangVien() == null || !lichDay.getGiangVien().getId().equals(giangVien.getId())) {
                throw new IllegalArgumentException("Khung giờ lịch dạy không thuộc gia sư được chọn!");
            }
            if (lichDay.getTrangThai() != TrangThaiLichDay.CON_TRONG) {
                throw new IllegalArgumentException("Khung giờ lịch dạy này hiện không còn trống!");
            }
            if (!request.getThoiGianBatDau().toLocalDate().equals(request.getThoiGianKetThuc().toLocalDate())) {
                throw new IllegalArgumentException("Ca học 1-1 phải bắt đầu và kết thúc trong cùng một ngày!");
            }
            if (lichDay.getThuTrongTuan() != null) {
                int thuDatLich = (request.getThoiGianBatDau().getDayOfWeek().getValue() % 7) + 1;
                if (thuDatLich != lichDay.getThuTrongTuan().getGiaTriThu()) {
                    throw new IllegalArgumentException("Ngày đặt lịch không khớp với thứ của khung giờ lịch dạy!");
                }
            }
            if (lichDay.getGioBatDau() != null && request.getThoiGianBatDau().toLocalTime().isBefore(lichDay.getGioBatDau())
                    || lichDay.getGioKetThuc() != null && request.getThoiGianKetThuc().toLocalTime().isAfter(lichDay.getGioKetThuc())) {
                throw new IllegalArgumentException("Khung giờ đặt lịch nằm ngoài giờ rảnh của gia sư!");
            }
        }

        BigDecimal hocPhi;
        if (lichDay != null && lichDay.getHocPhiMoiGio() != null && lichDay.getHocPhiMoiGio().compareTo(BigDecimal.ZERO) > 0) {
            hocPhi = lichDay.getHocPhiMoiGio()
                    .multiply(BigDecimal.valueOf(durationMinutes))
                    .divide(BigDecimal.valueOf(60), 0, RoundingMode.HALF_UP);
        } else {
            BigDecimal rawFee = request.getHocPhiCaHoc() != null
                    ? request.getHocPhiCaHoc().setScale(0, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            BigDecimal minTutorHourly = lichDayGiaSuRepository
                    .findByGiangVienIdAndTrangThaiOrderByGioBatDauAsc(giangVien.getId(), TrangThaiLichDay.CON_TRONG)
                    .stream()
                    .map(LichDayGiaSu::getHocPhiMoiGio)
                    .filter(p -> p != null && p.compareTo(BigDecimal.ZERO) > 0)
                    .min(BigDecimal::compareTo)
                    .orElse(null);
            BigDecimal effectiveMinHourly = minTutorHourly != null ? minTutorHourly : DEFAULT_MIN_HOURLY_1K1_VND;
            BigDecimal minSessionFee = effectiveMinHourly
                    .multiply(BigDecimal.valueOf(durationMinutes))
                    .divide(BigDecimal.valueOf(60), 0, RoundingMode.HALF_UP);
            if (rawFee.compareTo(minSessionFee) < 0) {
                throw new IllegalArgumentException(
                        "Học phí ca học không được thấp hơn mức tối thiểu (" + minSessionFee.toPlainString() + "đ)!");
            }
            hocPhi = rawFee;
        }
        if (hocPhi.compareTo(MIN_HOC_PHI_1K1_VND) < 0) {
            throw new IllegalArgumentException("Học phí ca học phải từ 1.000đ trở lên!");
        }

        BigDecimal tyLeSan = cauHinhHeThongService.layTyLeHoaHongSan();
        BigDecimal heSoSan = cauHinhHeThongService.layHeSoHoaHongSan();
        BigDecimal phiSanKhauTru = hocPhi.multiply(heSoSan).setScale(2, RoundingMode.HALF_UP);
        BigDecimal thucNhanGiaSu = hocPhi.subtract(phiSanKhauTru);

        DanhMuc monHoc = null;
        if (request.getMonHocId() != null) {
            monHoc = danhMucRepository.findById(request.getMonHocId()).orElse(null);
        }

        String maDatLich = "DL1K1-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        DatLich1k1 datLich = DatLich1k1.builder()
                .maDatLich(maDatLich)
                .hocVien(hocVien)
                .giangVien(giangVien)
                .monHoc(monHoc)
                .lichDayGiaSu(lichDay)
                .thoiGianBatDau(request.getThoiGianBatDau())
                .thoiGianKetThuc(request.getThoiGianKetThuc())
                .hocPhiCaHoc(hocPhi)
                .tyLeHoaHongSan(tyLeSan)
                .phiSanKhauTru(phiSanKhauTru)
                .thucNhanGiaSu(thucNhanGiaSu)
                .trangThai(TrangThaiDatLich.CHO_XAC_NHAN)
                .ghiChuHocVien(request.getGhiChuHocVien())
                .build();

        DatLich1k1 saved = datLich1k1Repository.save(datLich);
        log.info("Hoc vien ID {} da dat ca hoc 1-1 ma {} voi gia su ID {}", hocVienId, maDatLich, giangVien.getId());

        try {
            thongBaoService.taoThongBao(
                    giangVien.getNguoiDung().getId(),
                    "Yêu cầu ca học 1-1 mới",
                    "Học viên " + hocVien.getHoTen() + " vừa đặt lịch kèm 1-1 mã " + maDatLich + ". Vui lòng xác nhận.",
                    LoaiThongBao.CA_HOC_MOI,
                    "/tutor/ca-hoc");
        } catch (Exception e) {
            log.warn("Không thể gửi thông báo ca học mới tới gia sư: {}", e.getMessage());
        }

        return khoiTaoQuanHe(saved);
    }

    /**
     * Khởi tạo các quan hệ lazy cần cho DatLich1k1Dto.fromEntity() trước khi thoát transaction (open-in-view=false).
     */
    private DatLich1k1 khoiTaoQuanHe(DatLich1k1 caHoc) {
        if (caHoc == null) {
            return null;
        }
        Hibernate.initialize(caHoc.getHocVien());
        if (caHoc.getGiangVien() != null) {
            Hibernate.initialize(caHoc.getGiangVien());
            Hibernate.initialize(caHoc.getGiangVien().getNguoiDung());
        }
        Hibernate.initialize(caHoc.getMonHoc());
        return caHoc;
    }

    @Override
    @Transactional
    public DatLich1k1 giaSuPhanHoiCaHoc(Long giangVienId, Long datLichId, XacNhanCaHocRequest request) {
        DatLich1k1 caHoc = datLich1k1Repository.findByIdForUpdate(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getGiangVien().getId().equals(giangVienId)) {
            throw new AccessDeniedException("Bạn không có quyền điều phối ca học này!");
        }

        if (caHoc.getTrangThai() != TrangThaiDatLich.CHO_XAC_NHAN) {
            throw new IllegalArgumentException("Ca học này hiện không ở trạng thái chờ xác nhận (hiện tại: "
                    + caHoc.getTrangThai().getMoTa() + ")!");
        }

        if (request.isChapNhan()) {
            if (caHoc.getThoiGianBatDau() != null && caHoc.getThoiGianBatDau().isBefore(LocalDateTime.now())) {
                throw new IllegalArgumentException("Không thể chấp nhận ca học đã quá thời gian bắt đầu!");
            }
            caHoc.setTrangThai(TrangThaiDatLich.CHO_THANH_TOAN);
            log.info("Gia su ID {} da CHAP NHAN ca hoc 1-1 ma {}", giangVienId, caHoc.getMaDatLich());
        } else {
            caHoc.setTrangThai(TrangThaiDatLich.DA_HUY);
            caHoc.setLyDoHuy(request.getLyDoTuChoi() != null ? request.getLyDoTuChoi() : "Gia sư bận khung giờ này");
            log.info("Gia su ID {} da TU CHOI ca hoc 1-1 ma {}", giangVienId, caHoc.getMaDatLich());
        }

        DatLich1k1 saved = datLich1k1Repository.save(caHoc);

        try {
            if (request.isChapNhan()) {
                thongBaoService.taoThongBao(
                        caHoc.getHocVien().getId(),
                        "Gia sư đã đồng ý ca học kèm 1-1",
                        "Gia sư " + caHoc.getGiangVien().getNguoiDung().getHoTen() + " đã chấp nhận ca học "
                                + caHoc.getMaDatLich() + ". Vui lòng thanh toán ký quỹ để giữ chỗ.",
                        LoaiThongBao.DUYET_CA_HOC,
                        "/student/ca-hoc");
            } else {
                thongBaoService.taoThongBao(
                        caHoc.getHocVien().getId(),
                        "Ca học 1-1 không được chấp nhận",
                        "Gia sư " + caHoc.getGiangVien().getNguoiDung().getHoTen() + " đã từ chối ca học "
                                + caHoc.getMaDatLich() + ". Lý do: " + caHoc.getLyDoHuy(),
                        LoaiThongBao.TU_CHOI_CA_HOC,
                        "/student/ca-hoc");
            }
        } catch (Exception e) {
            log.warn("Lỗi khi gửi thông báo phản hồi ca học: {}", e.getMessage());
        }

        return khoiTaoQuanHe(saved);
    }

    @Override
    @Transactional
    public DatLich1k1 capNhatLinkMeet(Long giangVienId, Long datLichId, CapNhatLinkMeetRequest request) {
        DatLich1k1 caHoc = datLich1k1Repository.findById(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getGiangVien().getId().equals(giangVienId)) {
            throw new AccessDeniedException("Bạn không có quyền cập nhật link phòng học của ca học này!");
        }

        if (caHoc.getTrangThai() == TrangThaiDatLich.HOAN_THANH || caHoc.getTrangThai() == TrangThaiDatLich.DA_HUY) {
            throw new IllegalStateException("Không thể cập nhật link phòng học cho ca học đã hoàn tất hoặc đã hủy!");
        }

        String link = request.getLinkPhongHoc() != null ? request.getLinkPhongHoc().trim() : "";
        if (!link.matches("^https?://.+")) {
            throw new IllegalArgumentException("Link phòng học phải bắt đầu bằng http:// hoặc https://");
        }

        caHoc.setLinkPhongHoc(link);
        return khoiTaoQuanHe(datLich1k1Repository.save(caHoc));
    }

    @Override
    @Transactional
    public DatLich1k1 xacNhanThanhToanKyQuy(Long datLichId) {
        DatLich1k1 caHoc = datLich1k1Repository.findByIdForUpdate(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY) {
            log.info("Ca hoc 1-1 ma {} da duoc xac nhan ky quy truoc do (Idempotency check), bo qua xu ly lap.", caHoc.getMaDatLich());
            return khoiTaoQuanHe(caHoc);
        }

        if (caHoc.getTrangThai() != TrangThaiDatLich.CHO_THANH_TOAN) {
            throw new IllegalStateException("Không thể xác nhận ký quỹ cho ca học ở trạng thái: " + caHoc.getTrangThai().getMoTa());
        }

        caHoc.setTrangThai(TrangThaiDatLich.DA_THANH_TOAN_KY_QUY);
        log.info("Ca hoc 1-1 ma {} da duoc hoc vien thanh toan va SAN DANG KY QUY GIU TIEN", caHoc.getMaDatLich());
        DatLich1k1 saved = datLich1k1Repository.save(caHoc);

        try {
            // Báo học viên
            thongBaoService.taoThongBao(
                    caHoc.getHocVien().getId(),
                    "Ký quỹ ca học thành công!",
                    "Bạn đã ký quỹ học phí ca " + caHoc.getMaDatLich() + ". Phòng học trực tuyến đã sẵn sàng.",
                    LoaiThongBao.KY_QUY_THANH_CONG,
                    "/student/ca-hoc");
            // Báo gia sư
            thongBaoService.taoThongBao(
                    caHoc.getGiangVien().getNguoiDung().getId(),
                    "Học viên đã ký quỹ ca học 1-1",
                    "Học viên " + caHoc.getHocVien().getHoTen() + " đã ký quỹ học phí ca " + caHoc.getMaDatLich()
                            + ". Ca học đã sẵn sàng diễn ra.",
                    LoaiThongBao.KY_QUY_THANH_CONG,
                    "/tutor/ca-hoc");
        } catch (Exception e) {
            log.warn("Lỗi khi gửi thông báo ký quỹ ca học: {}", e.getMessage());
        }

        return khoiTaoQuanHe(saved);
    }

    @Override
    @Transactional
    public String taoLinkThanhToanPayOs(Long hocVienId, Long datLichId, String baseUrl) {
        DatLich1k1 caHoc = datLich1k1Repository.findByIdForUpdate(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getHocVien().getId().equals(hocVienId)) {
            throw new AccessDeniedException("Bạn không có quyền thanh toán cho ca học này!");
        }

        if (caHoc.getTrangThai() != TrangThaiDatLich.CHO_THANH_TOAN) {
            throw new IllegalArgumentException(
                    "Ca học phải được gia sư chấp nhận và ở trạng thái chờ thanh toán (hiện tại: " + caHoc.getTrangThai().getMoTa() + ")!");
        }

        if (caHoc.getHocPhiCaHoc() == null || caHoc.getHocPhiCaHoc().compareTo(MIN_HOC_PHI_1K1_VND) < 0) {
            throw new IllegalArgumentException("Học phí ca học phải từ 1.000đ trở lên để tạo liên kết thanh toán PayOS!");
        }

        if (caHoc.getOrderCodePayos() != null) {
            try {
                PaymentLink existingLink = payOS.paymentRequests().get(caHoc.getOrderCodePayos());
                if (existingLink != null && existingLink.getStatus() != null
                        && "PAID".equalsIgnoreCase(existingLink.getStatus().name())) {
                    throw new IllegalStateException("Ca học này đã được thanh toán trên PayOS, hệ thống đang đồng bộ trạng thái.");
                }
            } catch (IllegalStateException ise) {
                throw ise;
            } catch (Exception ignored) {
                // Nếu không truy vấn được link cũ trên PayOS (hết hạn/demo), tiếp tục tạo mã mới
            }
        }

        long orderCode = PayOsServiceImpl.nextOrderCode();
        caHoc.setOrderCodePayos(orderCode);
        datLich1k1Repository.save(caHoc);

        long amount = caHoc.getHocPhiCaHoc().setScale(0, RoundingMode.HALF_UP).longValue();
        String description = "KY QUY CA " + caHoc.getId();
        if (description.length() > 25) {
            description = description.substring(0, 25);
        }

        // Dùng bookingId thay vì id vì PayOS tự nối &id=<paymentLinkId dạng chuỗi hex> vào returnUrl
        String returnUrl = baseUrl + "/payment/payos-callback?type=1k1&bookingId=" + caHoc.getId();
        String cancelUrl = baseUrl + "/student/ca-hoc?cancel=true";

        List<PaymentLinkItem> items = List.of(
                PaymentLinkItem.builder()
                        .name("Ca hoc 1-1")
                        .quantity(1)
                        .price(amount)
                        .build());

        CreatePaymentLinkRequest paymentLinkRequest = CreatePaymentLinkRequest.builder()
                .orderCode(orderCode)
                .amount(amount)
                .description(description)
                .items(items)
                .returnUrl(returnUrl)
                .cancelUrl(cancelUrl)
                .build();

        try {
            CreatePaymentLinkResponse response = payOS.paymentRequests().create(paymentLinkRequest);
            if (response != null && response.getCheckoutUrl() != null && !response.getCheckoutUrl().isBlank()) {
                return response.getCheckoutUrl();
            }
            throw new IllegalStateException("Không nhận được checkoutUrl từ PayOS.");
        } catch (Exception e) {
            if (demoPaymentEnabled) {
                log.warn("PayOS createPaymentLink lỗi ở chế độ demo, chuyển callback nội bộ: {}", e.getMessage());
                return baseUrl + "/payment/payos-callback?type=1k1&bookingId=" + caHoc.getId() + "&orderCode=" + orderCode;
            }
            log.error("PayOS createPaymentLink thất bại cho ca học #{}: {}", caHoc.getId(), e.getMessage());
            throw new IllegalStateException("Không thể khởi tạo liên kết thanh toán PayOS. Vui lòng thử lại sau.", e);
        }
    }

    @Override
    @Transactional
    public DatLich1k1 xacNhanThanhToanKyQuyNgay(Long hocVienId, Long datLichId) {
        DatLich1k1 caHoc = datLich1k1Repository.findByIdForUpdate(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getHocVien().getId().equals(hocVienId)) {
            throw new AccessDeniedException("Bạn không có quyền thực hiện thao tác này!");
        }

        if (caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY) {
            return khoiTaoQuanHe(caHoc);
        }
        if (caHoc.getTrangThai() != TrangThaiDatLich.CHO_THANH_TOAN) {
            throw new IllegalArgumentException("Ca học phải được gia sư chấp nhận và ở trạng thái chờ thanh toán trước khi ký quỹ!");
        }

        NguoiDung hocVien = nguoiDungRepository.findByIdForUpdate(hocVienId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy học viên ID: " + hocVienId));
        BigDecimal soTien = caHoc.getHocPhiCaHoc() != null ? caHoc.getHocPhiCaHoc() : BigDecimal.ZERO;
        if (soTien.compareTo(BigDecimal.ZERO) > 0) {
            if (hocVien.getSoDuVi().compareTo(soTien) < 0) {
                throw new IllegalArgumentException("Số dư ví không đủ để thanh toán ký quỹ. Vui lòng nạp thêm tiền hoặc thanh toán qua VietQR PayOS!");
            }
            hocVien.setSoDuVi(hocVien.getSoDuVi().subtract(soTien));
            nguoiDungRepository.save(hocVien);
            log.info("Đã trừ {} VND từ ví học viên ID {} để thanh toán ký quỹ ca học {}", soTien, hocVienId, caHoc.getMaDatLich());
        }

        caHoc.setTrangThai(TrangThaiDatLich.DA_THANH_TOAN_KY_QUY);
        log.info("Hoc vien ID {} da thanh toan ky quy thanh cong ca hoc 1-1 ma {}", hocVienId, caHoc.getMaDatLich());
        return khoiTaoQuanHe(datLich1k1Repository.save(caHoc));
    }

    @Override
    @Transactional
    public DatLich1k1 danhGiaCaHoc(Long hocVienId, Long datLichId, int soSao, String nhanXet) {
        DatLich1k1 caHoc = datLich1k1Repository.findById(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getHocVien().getId().equals(hocVienId)) {
            throw new AccessDeniedException("Bạn không có quyền đánh giá ca học này!");
        }

        if (caHoc.getTrangThai() != TrangThaiDatLich.HOAN_THANH) {
            throw new IllegalArgumentException("Chỉ có thể đánh giá ca học đã hoàn tất!");
        }

        caHoc.setDanhGiaSao(Math.max(1, Math.min(5, soSao)));
        caHoc.setNhanXetHocVien(nhanXet != null ? nhanXet.trim() : "");
        log.info("Hoc vien ID {} da danh gia {} sao cho ca hoc 1-1 ma {}", hocVienId, soSao, caHoc.getMaDatLich());
        return khoiTaoQuanHe(datLich1k1Repository.save(caHoc));
    }

    @Override
    @Transactional
    public DatLich1k1 hoanTatCaHoc(Long giangVienId, Long datLichId) {
        DatLich1k1 caHoc = datLich1k1Repository.findByIdForUpdate(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getGiangVien().getId().equals(giangVienId)) {
            throw new AccessDeniedException("Bạn không có quyền xác nhận hoàn tất ca học này!");
        }

        if (caHoc.getTrangThai() != TrangThaiDatLich.DA_THANH_TOAN_KY_QUY
                && caHoc.getTrangThai() != TrangThaiDatLich.DANG_DIEN_RA) {
            throw new IllegalArgumentException("Chỉ có thể hoàn tất ca học đã được thanh toán ký quỹ!");
        }

        if (caHoc.getThoiGianKetThuc() != null && LocalDateTime.now().isBefore(caHoc.getThoiGianKetThuc())) {
            throw new IllegalStateException("Chưa thể xác nhận hoàn tất và giải ngân trước khi buổi học kết thúc!");
        }

        caHoc.setTrangThai(TrangThaiDatLich.HOAN_THANH);

        // Giải phóng học phí ký quỹ vào ví gia sư (khóa dòng để chống cộng trùng khi gọi đồng thời)
        HoSoGiangVien gv = hoSoGiangVienRepository.findByIdForUpdate(caHoc.getGiangVien().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ gia sư ID: " + giangVienId));
        BigDecimal soDuTruoc = gv.getSoDuVi() != null ? gv.getSoDuVi() : BigDecimal.ZERO;
        BigDecimal thucNhan = caHoc.getThucNhanGiaSu();
        BigDecimal soDuSau = soDuTruoc.add(thucNhan);

        gv.setSoDuVi(soDuSau);
        hoSoGiangVienRepository.save(gv);

        LichSuViTien ls = LichSuViTien.builder()
                .giangVien(gv)
                .soTienBienDong(thucNhan)
                .soDuTruoc(soDuTruoc)
                .soDuSau(soDuSau)
                .loaiGiaoDich(LoaiGiaoDichVi.TIEN_DAY_KEM_1K1)
                .maThamChieu(caHoc.getId())
                .moTaGiaoDich("Học phí ca dạy 1-1 mã " + caHoc.getMaDatLich() + " (Đã khấu trừ "
                        + caHoc.getTyLeHoaHongSan() + "% phí sàn)")
                .build();
        lichSuViTienRepository.save(ls);

        log.info("Hoan tat ca hoc 1-1 ma {}. Da giai phong {} VND ve vi gia su ID {}", caHoc.getMaDatLich(), thucNhan,
                giangVienId);
        DatLich1k1 saved = datLich1k1Repository.save(caHoc);

        try {
            // Thông báo giải ngân cho gia sư
            thongBaoService.taoThongBao(
                    caHoc.getGiangVien().getNguoiDung().getId(),
                    "Học phí ca dạy đã về ví tiền!",
                    "Hệ thống đã giải ngân " + thucNhan.longValue() + " đ vào ví của bạn cho ca " + caHoc.getMaDatLich()
                            + ".",
                    LoaiThongBao.GIAI_NGAN_VI,
                    "/tutor/vi-tien");
            // Thông báo hoàn tất cho học viên
            thongBaoService.taoThongBao(
                    caHoc.getHocVien().getId(),
                    "Ca học 1-1 đã hoàn tất",
                    "Ca học " + caHoc.getMaDatLich()
                            + " đã hoàn tất. Bạn hãy dành ít phút để đánh giá chất lượng gia sư nhé!",
                    LoaiThongBao.HE_THONG,
                    "/student/ca-hoc");
        } catch (Exception e) {
            log.warn("Lỗi khi gửi thông báo hoàn tất ca học: {}", e.getMessage());
        }

        return khoiTaoQuanHe(saved);
    }

    @Override
    @Transactional
    public DatLich1k1 hocVienHuyCaHoc(Long hocVienId, Long datLichId, String lyDoHuy) {
        DatLich1k1 caHoc = datLich1k1Repository.findByIdForUpdate(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getHocVien().getId().equals(hocVienId)) {
            throw new AccessDeniedException("Bạn không phải người đặt ca học này!");
        }

        if (caHoc.getTrangThai() != TrangThaiDatLich.CHO_XAC_NHAN
                && caHoc.getTrangThai() != TrangThaiDatLich.CHO_THANH_TOAN
                && caHoc.getTrangThai() != TrangThaiDatLich.DA_THANH_TOAN_KY_QUY) {
            throw new IllegalArgumentException(
                    "Chỉ có thể hủy ca học khi đang ở trạng thái chờ xác nhận, chờ thanh toán hoặc đã ký quỹ!");
        }

        // Nếu đã thanh toán ký quỹ, kiểm tra quy tắc hủy trước giờ học tối thiểu 2 tiếng
        if (caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY) {
            if (LocalDateTime.now().isAfter(caHoc.getThoiGianBatDau().minusHours(2))) {
                throw new IllegalArgumentException(
                        "Không thể hủy ca học khi còn dưới 2 tiếng trước giờ học theo quy định! Vui lòng liên hệ trực tiếp gia sư hoặc ban quản trị.");
            }
            hoanTienKyQuyVaoViHocVien(caHoc, lyDoHuy != null ? lyDoHuy : "Học viên hủy trước 2 tiếng");
            caHoc.setLyDoHuy((lyDoHuy != null && !lyDoHuy.isBlank() ? lyDoHuy : "Học viên hủy yêu cầu") + " (Đã hoàn 100% học phí vào ví)");
        } else {
            caHoc.setLyDoHuy(lyDoHuy != null && !lyDoHuy.isBlank() ? lyDoHuy : "Học viên hủy yêu cầu");
        }

        caHoc.setTrangThai(TrangThaiDatLich.DA_HUY);
        log.info("Hoc vien ID {} da huy ca hoc 1-1 ma {}", hocVienId, caHoc.getMaDatLich());
        return khoiTaoQuanHe(datLich1k1Repository.save(caHoc));
    }

    @Override
    @Transactional
    public DatLich1k1 giaSuHuyCaHoc(Long giangVienId, Long datLichId, String lyDoHuy) {
        DatLich1k1 caHoc = datLich1k1Repository.findByIdForUpdate(datLichId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + datLichId));

        if (!caHoc.getGiangVien().getId().equals(giangVienId)) {
            throw new AccessDeniedException("Bạn không có quyền điều phối ca học này!");
        }

        if (caHoc.getTrangThai() == TrangThaiDatLich.HOAN_THANH
                || caHoc.getTrangThai() == TrangThaiDatLich.DA_HUY
                || caHoc.getTrangThai() == TrangThaiDatLich.TRANH_CHAP) {
            throw new IllegalArgumentException("Không thể hủy ca học đã hoàn tất, đã hủy hoặc đang tranh chấp!");
        }

        if (caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY
                || caHoc.getTrangThai() == TrangThaiDatLich.DANG_DIEN_RA) {
            hoanTienKyQuyVaoViHocVien(caHoc, "Gia sư bận đột xuất hủy ca: " + (lyDoHuy != null ? lyDoHuy : ""));
            caHoc.setLyDoHuy("Gia sư hủy ca: " + (lyDoHuy != null && !lyDoHuy.isBlank() ? lyDoHuy : "Bận đột xuất") + " (Đã hoàn tiền cho học viên)");
        } else {
            caHoc.setLyDoHuy(lyDoHuy != null && !lyDoHuy.isBlank() ? lyDoHuy : "Gia sư hủy yêu cầu");
        }

        caHoc.setTrangThai(TrangThaiDatLich.DA_HUY);
        log.info("Gia su ID {} da huy ca hoc 1-1 ma {}", giangVienId, caHoc.getMaDatLich());

        try {
            thongBaoService.taoThongBao(
                    caHoc.getHocVien().getId(),
                    "Gia sư hủy ca học",
                    "Gia sư " + caHoc.getGiangVien().getNguoiDung().getHoTen() + " đã hủy ca học " + caHoc.getMaDatLich()
                            + ". Lý do: " + caHoc.getLyDoHuy(),
                    LoaiThongBao.HE_THONG,
                    "/student/ca-hoc");
        } catch (Exception e) {
            log.warn("Lỗi gửi thông báo gia sư hủy ca: {}", e.getMessage());
        }

        return khoiTaoQuanHe(datLich1k1Repository.save(caHoc));
    }

    @Override
    @Transactional
    public void hoanTienKyQuyVaoViHocVien(DatLich1k1 caHoc, String lyDo) {
        NguoiDung hocVien = nguoiDungRepository.findByIdForUpdate(caHoc.getHocVien().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy học viên để hoàn tiền"));
        BigDecimal soTien = caHoc.getHocPhiCaHoc() != null ? caHoc.getHocPhiCaHoc() : BigDecimal.ZERO;
        if (soTien.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        BigDecimal soDuTruoc = hocVien.getSoDuVi();
        BigDecimal soDuSau = soDuTruoc.add(soTien);
        hocVien.setSoDuVi(soDuSau);
        nguoiDungRepository.save(hocVien);

        log.info("Đã hoàn {} VND học phí ký quỹ ca {} vào ví học viên ID {} (Số dư trước: {}, sau: {})",
                soTien, caHoc.getMaDatLich(), hocVien.getId(), soDuTruoc, soDuSau);

        try {
            thongBaoService.taoThongBao(
                    hocVien.getId(),
                    "Hoàn học phí ký quỹ ca học 1-1",
                    "Bạn đã được hoàn " + NumberFormat.getNumberInstance(Locale.GERMANY).format(soTien) + " đ vào số dư ví do ca học "
                            + caHoc.getMaDatLich() + " bị hủy. Lý do: " + lyDo,
                    LoaiThongBao.HE_THONG,
                    "/student/ca-hoc");
        } catch (Exception e) {
            log.warn("Lỗi gửi thông báo hoàn tiền ví học viên: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DatLich1k1Dto> layDanhSachCaHocCuaGiaSu(Long giangVienId, TrangThaiDatLich trangThai) {
        List<DatLich1k1> list = datLich1k1Repository.findByGiangVienIdOrderByThoiGianBatDauDesc(giangVienId);
        if (trangThai != null) {
            list = list.stream().filter(c -> c.getTrangThai() == trangThai).toList();
        }
        return list.stream().map(DatLich1k1Dto::fromEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DatLich1k1Dto> layDanhSachCaHocCuaHocVien(Long hocVienId) {
        return datLich1k1Repository.findByHocVienIdOrderByThoiGianBatDauDesc(hocVienId)
                .stream()
                .map(DatLich1k1Dto::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DatLich1k1Dto layChiTietCaHoc(Long id) {
        return datLich1k1Repository.findById(id)
                .map(DatLich1k1Dto::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca học ID: " + id));
    }
}
