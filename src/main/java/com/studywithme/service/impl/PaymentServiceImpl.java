package com.studywithme.service.impl;

import com.studywithme.dto.cart.CheckoutRequest;
import com.studywithme.dto.cart.PaymentResultDto;
import com.studywithme.entity.*;
import com.studywithme.entity.enums.admin.TrangThaiKhoaHoc;
import com.studywithme.entity.enums.giaovien.TrangThaiLopHoc;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import com.studywithme.entity.enums.shared.PhuongThucThanhToan;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.*;
import com.studywithme.service.PayOsService;
import com.studywithme.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.payos.model.v2.paymentRequests.PaymentLink;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private static final long SYNC_COOLDOWN_MS = 30_000L;
    private final java.util.concurrent.ConcurrentHashMap<Long, Long> lastSyncAttemptMs = new java.util.concurrent.ConcurrentHashMap<>();

    private boolean shouldSkipSync(Long orderCode) {
        if (orderCode == null) return true;
        long now = System.currentTimeMillis();
        if (lastSyncAttemptMs.size() > 2000) {
            lastSyncAttemptMs.clear();
        }
        Long prev = lastSyncAttemptMs.put(orderCode, now);
        return prev != null && (now - prev) < SYNC_COOLDOWN_MS;
    }

    private final DonHangRepository donHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final KhoaHocRepository khoaHocRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final DangKyLopHocRepository dangKyLopHocRepository;
    private final GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository;
    private final DatLich1k1Repository datLich1k1Repository;
    private final PayOsService payOsService;

    @Override
    @Transactional
    public Map<String, String> taoDonHangVaLayUrlPayOs(CheckoutRequest request, NguoiDung nguoiDung, String baseUrl) {
        List<Long> distinctCourseIds = request.getCourseIds() == null ? List.of()
                : request.getCourseIds().stream().filter(Objects::nonNull).distinct().toList();
        List<Long> distinctClassIds = request.getClassIds() == null ? List.of()
                : request.getClassIds().stream().filter(Objects::nonNull).distinct().toList();
        if (distinctCourseIds.isEmpty() && distinctClassIds.isEmpty()) {
            throw new IllegalArgumentException("Đơn hàng phải chứa ít nhất 1 khóa học hoặc lớp học trực tuyến.");
        }

        List<KhoaHoc> khoaHocs = distinctCourseIds.isEmpty() ? List.of() : khoaHocRepository.findAllById(distinctCourseIds);
        if (khoaHocs.size() != distinctCourseIds.size()) {
            throw new ResourceNotFoundException("Một hoặc nhiều khóa học trong giỏ hàng không tồn tại.");
        }

        List<LopHocTrucTuyen> lopHocs = distinctClassIds.isEmpty() ? List.of() : lopHocTrucTuyenRepository.findAllById(distinctClassIds);
        if (lopHocs.size() != distinctClassIds.size()) {
            throw new ResourceNotFoundException("Một hoặc nhiều lớp học trực tuyến không tồn tại.");
        }

        BigDecimal tongTien = BigDecimal.ZERO;
        for (KhoaHoc kh : khoaHocs) {
            if (kh.getTrangThai() != TrangThaiKhoaHoc.DA_XUAT_BAN) {
                throw new IllegalArgumentException("Khóa học '" + kh.getTieuDe() + "' hiện chưa được xuất bản để mua.");
            }
            if (ghiDanhKhoaHocRepository.existsByNguoiDungIdAndKhoaHocId(nguoiDung.getId(), kh.getId())) {
                throw new IllegalArgumentException("Bạn đã sở hữu khóa học '" + kh.getTieuDe() + "' trước đó.");
            }
            if (kh.getGiangVien() != null && kh.getGiangVien().getNguoiDung() != null
                    && kh.getGiangVien().getNguoiDung().getId().equals(nguoiDung.getId())) {
                throw new IllegalArgumentException("Bạn không thể tự mua khóa học do chính mình tạo.");
            }
            BigDecimal gia = (kh.getGiaKhuyenMai() != null && kh.getGiaKhuyenMai().compareTo(BigDecimal.ZERO) >= 0)
                    ? kh.getGiaKhuyenMai()
                    : (kh.getGiaGoc() != null ? kh.getGiaGoc() : BigDecimal.ZERO);
            if (gia.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Giá khóa học không hợp lệ.");
            }
            tongTien = tongTien.add(gia);
        }

        for (LopHocTrucTuyen lh : lopHocs) {
            if (lh.getTrangThai() != TrangThaiLopHoc.DANG_MO_DANG_KY) {
                throw new IllegalArgumentException("Lớp học '" + lh.getTieuDeLop() + "' hiện không mở đăng ký.");
            }
            if (dangKyLopHocRepository.existsByHocVienIdAndLopHocId(nguoiDung.getId(), lh.getId())) {
                throw new IllegalArgumentException("Bạn đã đăng ký lớp học '" + lh.getTieuDeLop() + "' trước đó.");
            }
            if (lh.getSiSoToiDa() != null && lh.getSiSoToiDa() > 0
                    && dangKyLopHocRepository.countByLopHocId(lh.getId()) >= lh.getSiSoToiDa()) {
                throw new IllegalArgumentException("Lớp học '" + lh.getTieuDeLop() + "' đã đủ sĩ số.");
            }
            if (lh.getGiangVien() != null && lh.getGiangVien().getNguoiDung() != null
                    && lh.getGiangVien().getNguoiDung().getId().equals(nguoiDung.getId())) {
                throw new IllegalArgumentException("Bạn không thể tự đăng ký lớp học do chính mình mở.");
            }
            BigDecimal gia = lh.getHocPhiMoiHocVien() != null ? lh.getHocPhiMoiHocVien() : BigDecimal.ZERO;
            if (gia.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Học phí lớp học không hợp lệ.");
            }
            tongTien = tongTien.add(gia);
        }

        String maDonHang = "SWM-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        DonHang donHang = DonHang.builder()
                .maDonHang(maDonHang)
                .nguoiDung(nguoiDung)
                .tongTienThanhToan(tongTien)
                .phuongThucThanhToan(PhuongThucThanhToan.PAYOS)
                .trangThaiThanhToan(TrangThaiThanhToan.CHO_THANH_TOAN)
                .build();
        donHang = donHangRepository.save(donHang);

        for (KhoaHoc kh : khoaHocs) {
            BigDecimal giaBan = (kh.getGiaKhuyenMai() != null && kh.getGiaKhuyenMai().compareTo(BigDecimal.ZERO) >= 0)
                    ? kh.getGiaKhuyenMai()
                    : (kh.getGiaGoc() != null ? kh.getGiaGoc() : BigDecimal.ZERO);

            ChiTietDonHang chiTiet = ChiTietDonHang.builder()
                    .donHang(donHang)
                    .loaiSanPham(LoaiSanPhamDonHang.KHOA_HOC_VIDEO)
                    .sanPhamId(kh.getId())
                    .donGia(giaBan)
                    .build();
            chiTietDonHangRepository.save(chiTiet);
            donHang.getDanhSachChiTiet().add(chiTiet);
        }

        for (LopHocTrucTuyen lh : lopHocs) {
            BigDecimal giaBan = lh.getHocPhiMoiHocVien() != null ? lh.getHocPhiMoiHocVien() : BigDecimal.ZERO;

            ChiTietDonHang chiTiet = ChiTietDonHang.builder()
                    .donHang(donHang)
                    .loaiSanPham(LoaiSanPhamDonHang.LOP_HOC_GIA_SU)
                    .sanPhamId(lh.getId())
                    .donGia(giaBan)
                    .build();
            chiTietDonHangRepository.save(chiTiet);
            donHang.getDanhSachChiTiet().add(chiTiet);
        }

        // Trường hợp đặc biệt: Khóa học miễn phí (0 đ) - kích hoạt ngay không qua payOS
        if (tongTien.compareTo(BigDecimal.ZERO) <= 0) {
            long freeOrderCode = PayOsServiceImpl.nextOrderCode();
            donHang.setOrderCodePayos(freeOrderCode);
            donHangRepository.save(donHang);

            payOsService.kichHoatDonHang(freeOrderCode, "FREE_" + freeOrderCode, 0L);

            Map<String, String> response = new HashMap<>();
            response.put("maDonHang", maDonHang);
            response.put("paymentUrl", (baseUrl != null ? baseUrl : "") + "/payment/payos-callback?orderCode=" + freeOrderCode);
            response.put("tongTien", "0");
            response.put("orderCode", String.valueOf(freeOrderCode));
            return response;
        }

        String paymentUrl = payOsService.taoLinkThanhToan(donHang, baseUrl);

        Map<String, String> response = new HashMap<>();
        response.put("maDonHang", maDonHang);
        response.put("paymentUrl", paymentUrl);
        response.put("tongTien", tongTien.toString());
        response.put("orderCode", donHang.getOrderCodePayos() != null ? donHang.getOrderCodePayos().toString() : "");
        return response;
    }

    @Override
    @Transactional
    public PaymentResultDto xuLyPayOsCallback(Long orderCode) {
        if (orderCode == null) {
            return PaymentResultDto.builder()
                    .thanhCong(false)
                    .maLoi("INVALID_ORDER_CODE")
                    .thongDiep("Mã đơn hàng payOS không hợp lệ.")
                    .build();
        }

        DonHang donHang = donHangRepository.findByOrderCodePayos(orderCode).orElse(null);
        if (donHang == null) {
            DatLich1k1 caHoc = datLich1k1Repository.findByOrderCodePayos(orderCode).orElse(null);
            if (caHoc != null) {
                return xuLyPayOsCallback1k1(caHoc, orderCode);
            }
            return PaymentResultDto.builder()
                    .thanhCong(false)
                    .maLoi("ORDER_NOT_FOUND")
                    .thongDiep("Không tìm thấy đơn hàng trên hệ thống.")
                    .build();
        }

        List<String> tenKhoaHocs = new ArrayList<>();
        List<ChiTietDonHang> danhSachChiTiet = chiTietDonHangRepository.findByDonHangId(donHang.getId());
        if (danhSachChiTiet != null) {
            for (ChiTietDonHang ct : danhSachChiTiet) {
                if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                    khoaHocRepository.findById(ct.getSanPhamId()).ifPresent(kh -> tenKhoaHocs.add(kh.getTieuDe()));
                } else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) {
                    lopHocTrucTuyenRepository.findById(ct.getSanPhamId()).ifPresent(lh -> tenKhoaHocs.add(lh.getTieuDeLop()));
                }
            }
        }

        // 1. Nếu đã được thanh toán qua Webhook trước đó
        if (donHang.getTrangThaiThanhToan() == TrangThaiThanhToan.DA_THANH_TOAN) {
            return PaymentResultDto.builder()
                    .thanhCong(true)
                    .maDonHang(donHang.getMaDonHang())
                    .maGiaoDich(donHang.getMaGiaoDichPayos() != null ? donHang.getMaGiaoDichPayos() : String.valueOf(orderCode))
                    .soTien(donHang.getTongTienThanhToan())
                    .nganHang("VietQR / payOS")
                    .thoiGianThanhToan(donHang.getNgayThanhToan() != null ? donHang.getNgayThanhToan() : LocalDateTime.now())
                    .danhSachKhoaHoc(tenKhoaHocs)
                    .thongDiep("Thanh toán đơn hàng qua VietQR payOS thành công.")
                    .build();
        }

        if (donHang.getTrangThaiThanhToan() != TrangThaiThanhToan.CHO_THANH_TOAN) {
            return PaymentResultDto.builder()
                    .thanhCong(false)
                    .maDonHang(donHang.getMaDonHang())
                    .maLoi(donHang.getTrangThaiThanhToan().name())
                    .thongDiep("Đơn hàng đã bị hủy hoặc không ở trạng thái chờ thanh toán.")
                    .soTien(donHang.getTongTienThanhToan())
                    .build();
        }

        // 2. Nếu chưa, tra cứu trực tiếp trạng thái đơn hàng từ payOS Server
        PaymentLink linkInfo = payOsService.layThongTinThanhToan(orderCode);
        if (linkInfo != null && linkInfo.getStatus() != null) {
            String statusName = linkInfo.getStatus().name();

            if ("PAID".equalsIgnoreCase(statusName)) {
                long expectedVal = donHang.getTongTienThanhToan() != null ? donHang.getTongTienThanhToan().longValue() : 0L;
                Long amountPaid = linkInfo.getAmountPaid();
                if (expectedVal > 0 && (amountPaid == null || amountPaid < expectedVal)) {
                    return PaymentResultDto.builder()
                            .thanhCong(false)
                            .maDonHang(donHang.getMaDonHang())
                            .maLoi("AMOUNT_MISMATCH")
                            .thongDiep("Số tiền đã thanh toán trên PayOS chưa đủ tổng giá trị đơn hàng.")
                            .soTien(donHang.getTongTienThanhToan())
                            .build();
                }
                boolean activated = payOsService.kichHoatDonHang(orderCode, String.valueOf(orderCode), amountPaid != null ? amountPaid : expectedVal);
                if (!activated) {
                    return PaymentResultDto.builder()
                            .thanhCong(false)
                            .maDonHang(donHang.getMaDonHang())
                            .maLoi("ACTIVATION_FAILED")
                            .thongDiep("Không thể kích hoạt đơn hàng. Vui lòng liên hệ hỗ trợ.")
                            .soTien(donHang.getTongTienThanhToan())
                            .build();
                }

                return PaymentResultDto.builder()
                        .thanhCong(true)
                        .maDonHang(donHang.getMaDonHang())
                        .maGiaoDich(String.valueOf(orderCode))
                        .soTien(donHang.getTongTienThanhToan())
                        .nganHang("VietQR / payOS")
                        .thoiGianThanhToan(LocalDateTime.now())
                        .danhSachKhoaHoc(tenKhoaHocs)
                        .thongDiep("Thanh toán đơn hàng qua VietQR payOS thành công.")
                        .build();
            }

            if ("CANCELLED".equalsIgnoreCase(statusName) || "EXPIRED".equalsIgnoreCase(statusName)) {
                donHang.setTrangThaiThanhToan(TrangThaiThanhToan.DA_HUY);
                donHangRepository.save(donHang);

                return PaymentResultDto.builder()
                        .thanhCong(false)
                        .maDonHang(donHang.getMaDonHang())
                        .maLoi(statusName.toUpperCase())
                        .thongDiep("Giao dịch đã bị hủy hoặc hết hạn trên cổng thanh toán VietQR payOS.")
                        .soTien(donHang.getTongTienThanhToan())
                        .build();
            }
        }

        // 3. Đang chờ chuyển khoản hoặc chưa nhận được tiền
        return PaymentResultDto.builder()
                .thanhCong(false)
                .maDonHang(donHang.getMaDonHang())
                .maLoi("PENDING")
                .thongDiep("Giao dịch đang chờ thanh toán hoặc chưa hoàn tất chuyển khoản.")
                .soTien(donHang.getTongTienThanhToan())
                .build();
    }

    private PaymentResultDto xuLyPayOsCallback1k1(DatLich1k1 caHoc, Long orderCode) {
        String title = "Ca học 1-1" + (caHoc.getGiangVien() != null && caHoc.getGiangVien().getNguoiDung() != null
                ? " với " + caHoc.getGiangVien().getNguoiDung().getHoTen()
                : "");

        if (caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY) {
            return PaymentResultDto.builder()
                    .thanhCong(true)
                    .maDonHang(caHoc.getMaDatLich())
                    .maGiaoDich(caHoc.getMaGiaoDichPayos() != null ? caHoc.getMaGiaoDichPayos() : String.valueOf(orderCode))
                    .soTien(caHoc.getHocPhiCaHoc())
                    .nganHang("VietQR / payOS")
                    .thoiGianThanhToan(LocalDateTime.now())
                    .danhSachKhoaHoc(List.of(title))
                    .thongDiep("Thanh toán ký quỹ ca học 1-1 qua VietQR payOS thành công!")
                    .build();
        }

        if (caHoc.getTrangThai() != TrangThaiDatLich.CHO_THANH_TOAN
                && caHoc.getTrangThai() != TrangThaiDatLich.CHO_XAC_NHAN) {
            return PaymentResultDto.builder()
                    .thanhCong(false)
                    .maDonHang(caHoc.getMaDatLich())
                    .maLoi(caHoc.getTrangThai().name())
                    .thongDiep("Ca học đã bị hủy hoặc không ở trạng thái chờ thanh toán.")
                    .soTien(caHoc.getHocPhiCaHoc())
                    .build();
        }

        PaymentLink linkInfo = payOsService.layThongTinThanhToan(orderCode);
        if (linkInfo != null && linkInfo.getStatus() != null) {
            String statusName = linkInfo.getStatus().name();
            if ("PAID".equalsIgnoreCase(statusName)) {
                long expectedVal = caHoc.getHocPhiCaHoc() != null ? caHoc.getHocPhiCaHoc().longValue() : 0L;
                Long amountPaid = linkInfo.getAmountPaid();
                if (expectedVal > 0 && (amountPaid == null || amountPaid < expectedVal)) {
                    return PaymentResultDto.builder()
                            .thanhCong(false)
                            .maDonHang(caHoc.getMaDatLich())
                            .maLoi("AMOUNT_MISMATCH")
                            .thongDiep("Số tiền đã thanh toán trên PayOS chưa đủ học phí ca học.")
                            .soTien(caHoc.getHocPhiCaHoc())
                            .build();
                }
                boolean activated = payOsService.kichHoatDonHang(orderCode, String.valueOf(orderCode),
                        amountPaid != null ? amountPaid : expectedVal);
                if (!activated) {
                    return PaymentResultDto.builder()
                            .thanhCong(false)
                            .maDonHang(caHoc.getMaDatLich())
                            .maLoi("ACTIVATION_FAILED")
                            .thongDiep("Không thể kích hoạt ký quỹ ca học. Vui lòng liên hệ hỗ trợ.")
                            .soTien(caHoc.getHocPhiCaHoc())
                            .build();
                }
                return PaymentResultDto.builder()
                        .thanhCong(true)
                        .maDonHang(caHoc.getMaDatLich())
                        .maGiaoDich(String.valueOf(orderCode))
                        .soTien(caHoc.getHocPhiCaHoc())
                        .nganHang("VietQR / payOS")
                        .thoiGianThanhToan(LocalDateTime.now())
                        .danhSachKhoaHoc(List.of(title))
                        .thongDiep("Thanh toán ký quỹ ca học 1-1 qua VietQR payOS thành công!")
                        .build();
            }
            if ("CANCELLED".equalsIgnoreCase(statusName) || "EXPIRED".equalsIgnoreCase(statusName)) {
                caHoc.setOrderCodePayos(null);
                datLich1k1Repository.save(caHoc);
                return PaymentResultDto.builder()
                        .thanhCong(false)
                        .maDonHang(caHoc.getMaDatLich())
                        .maLoi(statusName.toUpperCase())
                        .thongDiep("Giao dịch ký quỹ đã bị hủy hoặc hết hạn trên cổng VietQR payOS.")
                        .soTien(caHoc.getHocPhiCaHoc())
                        .build();
            }
        }

        return PaymentResultDto.builder()
                .thanhCong(false)
                .maDonHang(caHoc.getMaDatLich())
                .maLoi("PENDING")
                .thongDiep("Giao dịch ký quỹ đang chờ thanh toán hoặc chưa hoàn tất chuyển khoản.")
                .soTien(caHoc.getHocPhiCaHoc())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DonHang layDonHangTheoMa(String maDonHang) {
        return donHangRepository.findByMaDonHang(maDonHang)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng với mã: " + maDonHang));
    }

    @Override
    public int dongBoDonHangChoThanhToan(Long nguoiDungId) {
        if (nguoiDungId == null) {
            return 0;
        }
        List<DonHang> pendingOrders = donHangRepository
                .findTop5ByNguoiDungIdAndTrangThaiThanhToanAndOrderCodePayosIsNotNullOrderByNgayTaoDonDesc(
                        nguoiDungId, TrangThaiThanhToan.CHO_THANH_TOAN);
        int activated = 0;
        for (DonHang dh : pendingOrders) {
            if (shouldSkipSync(dh.getOrderCodePayos())) {
                continue;
            }
            try {
                PaymentLink linkInfo = payOsService.layThongTinThanhToan(dh.getOrderCodePayos());
                if (linkInfo == null || linkInfo.getStatus() == null) {
                    continue;
                }
                String statusName = linkInfo.getStatus().name();
                if ("PAID".equalsIgnoreCase(statusName)) {
                    long expectedVal = dh.getTongTienThanhToan() != null ? dh.getTongTienThanhToan().longValue() : 0L;
                    Long amountPaid = linkInfo.getAmountPaid();
                    if (expectedVal == 0 || (amountPaid != null && amountPaid >= expectedVal)) {
                        if (payOsService.kichHoatDonHang(dh.getOrderCodePayos(), String.valueOf(dh.getOrderCodePayos()),
                                amountPaid != null ? amountPaid : expectedVal)) {
                            activated++;
                        }
                    }
                } else if ("CANCELLED".equalsIgnoreCase(statusName) || "EXPIRED".equalsIgnoreCase(statusName)) {
                    dh.setTrangThaiThanhToan(TrangThaiThanhToan.DA_HUY);
                    donHangRepository.save(dh);
                }
            } catch (Exception e) {
                log.warn("Bỏ qua lỗi đối soát PayOS cho đơn #{}: {}", dh.getMaDonHang(), e.getMessage());
            }
        }
        return activated;
    }

    @Override
    public int dongBoCaHoc1k1ChoThanhToanHocVien(Long hocVienId) {
        if (hocVienId == null) {
            return 0;
        }
        return dongBoDanhSachCaHoc1k1(datLich1k1Repository
                .findTop5ByHocVienIdAndTrangThaiInAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
                        hocVienId, List.of(TrangThaiDatLich.CHO_THANH_TOAN, TrangThaiDatLich.CHO_XAC_NHAN)));
    }

    @Override
    public int dongBoCaHoc1k1ChoThanhToanGiaSu(Long giangVienId) {
        if (giangVienId == null) {
            return 0;
        }
        return dongBoDanhSachCaHoc1k1(datLich1k1Repository
                .findTop5ByGiangVienIdAndTrangThaiInAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
                        giangVienId, List.of(TrangThaiDatLich.CHO_THANH_TOAN, TrangThaiDatLich.CHO_XAC_NHAN)));
    }

    private int dongBoDanhSachCaHoc1k1(List<DatLich1k1> pendingSessions) {
        int activated = 0;
        for (DatLich1k1 caHoc : pendingSessions) {
            if (shouldSkipSync(caHoc.getOrderCodePayos())) {
                continue;
            }
            try {
                PaymentLink linkInfo = payOsService.layThongTinThanhToan(caHoc.getOrderCodePayos());
                if (linkInfo == null || linkInfo.getStatus() == null) {
                    continue;
                }
                String statusName = linkInfo.getStatus().name();
                if ("PAID".equalsIgnoreCase(statusName)) {
                    long expectedVal = caHoc.getHocPhiCaHoc() != null ? caHoc.getHocPhiCaHoc().longValue() : 0L;
                    Long amountPaid = linkInfo.getAmountPaid();
                    if (expectedVal == 0 || (amountPaid != null && amountPaid >= expectedVal)) {
                        if (payOsService.kichHoatDonHang(caHoc.getOrderCodePayos(),
                                String.valueOf(caHoc.getOrderCodePayos()),
                                amountPaid != null ? amountPaid : expectedVal)) {
                            activated++;
                        }
                    }
                } else if ("CANCELLED".equalsIgnoreCase(statusName) || "EXPIRED".equalsIgnoreCase(statusName)) {
                    caHoc.setOrderCodePayos(null);
                    datLich1k1Repository.save(caHoc);
                }
            } catch (Exception e) {
                log.warn("Bỏ qua lỗi đối soát PayOS cho ca học 1-1 #{}: {}", caHoc.getMaDatLich(), e.getMessage());
            }
        }
        return activated;
    }
}
