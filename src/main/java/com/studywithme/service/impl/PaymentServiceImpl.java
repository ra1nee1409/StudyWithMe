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
import com.studywithme.entity.enums.shared.VaiTroName;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.*;
import com.studywithme.service.PayOsService;
import com.studywithme.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.payos.model.v2.paymentRequests.PaymentLink;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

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
    private final TransactionTemplate transactionTemplate;

    @Override
    @Transactional
    public Map<String, String> taoDonHangVaLayUrlPayOs(CheckoutRequest request, NguoiDung nguoiDung, String baseUrl) {
        boolean isTutor = nguoiDung != null && nguoiDung.getDanhSachVaiTro() != null
                && nguoiDung.getDanhSachVaiTro().stream()
                        .anyMatch(v -> v.getTenVaiTro() == VaiTroName.ROLE_GIANG_VIEN);
        if (isTutor) {
            throw new IllegalArgumentException("Tài khoản giảng viên không được phép mua khóa học hoặc lớp học trực tuyến.");
        }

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
            BigDecimal gia = resolveCoursePrice(kh);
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
            saveOrderItem(donHang, LoaiSanPhamDonHang.KHOA_HOC_VIDEO, kh.getId(), resolveCoursePrice(kh));
        }

        for (LopHocTrucTuyen lh : lopHocs) {
            BigDecimal giaBan = lh.getHocPhiMoiHocVien() != null ? lh.getHocPhiMoiHocVien() : BigDecimal.ZERO;
            saveOrderItem(donHang, LoaiSanPhamDonHang.LOP_HOC_GIA_SU, lh.getId(), giaBan);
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

    private record CallbackSnapshot(
            boolean is1k1,
            Long entityId,
            String code,
            BigDecimal amount,
            String maGiaoDich,
            LocalDateTime paidAt,
            List<String> items,
            boolean alreadyPaid,
            boolean canPay,
            String currentStatusName) {}

    @Override
    public PaymentResultDto xuLyPayOsCallback(Long orderCode) {
        if (orderCode == null) {
            return PaymentResultDto.builder()
                    .thanhCong(false)
                    .maLoi("INVALID_ORDER_CODE")
                    .thongDiep("Mã đơn hàng payOS không hợp lệ.")
                    .build();
        }

        // Đọc snapshot trong giao dịch ngắn trước khi gọi HTTP sang PayOS (tránh giữ transaction & cache cấp 1 làm cũ dữ liệu)
        CallbackSnapshot snap = transactionTemplate.execute(status -> {
            DonHang donHang = donHangRepository.findByOrderCodePayos(orderCode).orElse(null);
            if (donHang != null) {
                List<String> titles = resolveItemTitles(chiTietDonHangRepository.findByDonHangId(donHang.getId()));
                return new CallbackSnapshot(
                        false,
                        donHang.getId(),
                        donHang.getMaDonHang(),
                        donHang.getTongTienThanhToan(),
                        donHang.getMaGiaoDichPayos(),
                        donHang.getNgayThanhToan(),
                        titles,
                        donHang.getTrangThaiThanhToan() == TrangThaiThanhToan.DA_THANH_TOAN,
                        donHang.getTrangThaiThanhToan() == TrangThaiThanhToan.CHO_THANH_TOAN,
                        donHang.getTrangThaiThanhToan().name());
            }
            DatLich1k1 caHoc = datLich1k1Repository.findByOrderCodePayos(orderCode).orElse(null);
            if (caHoc != null) {
                String title = "Ca học 1-1" + (caHoc.getGiangVien() != null && caHoc.getGiangVien().getNguoiDung() != null
                        ? " với " + caHoc.getGiangVien().getNguoiDung().getHoTen()
                        : "");
                return new CallbackSnapshot(
                        true,
                        caHoc.getId(),
                        caHoc.getMaDatLich(),
                        caHoc.getHocPhiCaHoc(),
                        caHoc.getMaGiaoDichPayos(),
                        LocalDateTime.now(),
                        List.of(title),
                        caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY,
                        caHoc.getTrangThai() == TrangThaiDatLich.CHO_THANH_TOAN,
                        caHoc.getTrangThai().name());
            }
            return null;
        });

        if (snap == null) {
            return PaymentResultDto.builder()
                    .thanhCong(false)
                    .maLoi("ORDER_NOT_FOUND")
                    .thongDiep("Không tìm thấy đơn hàng trên hệ thống.")
                    .build();
        }

        if (snap.alreadyPaid()) {
            return buildSuccessResult(
                    snap.code(),
                    snap.maGiaoDich() != null ? snap.maGiaoDich() : String.valueOf(orderCode),
                    snap.amount(),
                    snap.paidAt() != null ? snap.paidAt() : LocalDateTime.now(),
                    snap.items(),
                    snap.is1k1()
                            ? "Thanh toán ký quỹ ca học 1-1 qua VietQR payOS thành công!"
                            : "Thanh toán đơn hàng qua VietQR payOS thành công.");
        }

        if (!snap.canPay()) {
            return buildFailureResult(
                    snap.code(),
                    snap.currentStatusName(),
                    snap.is1k1()
                            ? "Ca học đã bị hủy hoặc không ở trạng thái chờ thanh toán."
                            : "Đơn hàng đã bị hủy hoặc không ở trạng thái chờ thanh toán.",
                    snap.amount());
        }

        return verifyPayOsOrderFromServer(
                orderCode,
                snap.code(),
                snap.amount(),
                snap.items(),
                snap.is1k1() ? "Thanh toán ký quỹ ca học 1-1 qua VietQR payOS thành công!" : "Thanh toán đơn hàng qua VietQR payOS thành công.",
                snap.is1k1() ? "Số tiền đã thanh toán trên PayOS chưa đủ học phí ca học." : "Số tiền đã thanh toán trên PayOS chưa đủ tổng giá trị đơn hàng.",
                snap.is1k1() ? "Không thể kích hoạt ký quỹ ca học. Vui lòng liên hệ hỗ trợ." : "Không thể kích hoạt đơn hàng. Vui lòng liên hệ hỗ trợ.",
                snap.is1k1() ? "Giao dịch ký quỹ đã bị hủy hoặc hết hạn trên cổng VietQR payOS." : "Giao dịch đã bị hủy hoặc hết hạn trên cổng thanh toán VietQR payOS.",
                snap.is1k1() ? "Giao dịch ký quỹ đang chờ thanh toán hoặc chưa hoàn tất chuyển khoản." : "Giao dịch đang chờ thanh toán hoặc chưa hoàn tất chuyển khoản.",
                snap.is1k1()
                        ? () -> xoaOrderCode1k1NeuConCho(snap.entityId(), orderCode)
                        : () -> huyDonHangNeuConCho(snap.entityId(), orderCode));
    }

    private void huyDonHangNeuConCho(Long donHangId, Long expectedOrderCode) {
        transactionTemplate.executeWithoutResult(status ->
                donHangRepository.findByOrderCodePayosForUpdate(expectedOrderCode).ifPresent(fresh -> {
                    if (fresh.getId().equals(donHangId)
                            && fresh.getTrangThaiThanhToan() == TrangThaiThanhToan.CHO_THANH_TOAN) {
                        fresh.setTrangThaiThanhToan(TrangThaiThanhToan.DA_HUY);
                        donHangRepository.save(fresh);
                    }
                })
        );
    }

    private void xoaOrderCode1k1NeuConCho(Long caHocId, Long expectedOrderCode) {
        transactionTemplate.executeWithoutResult(status ->
                datLich1k1Repository.findByIdForUpdate(caHocId).ifPresent(fresh -> {
                    if (fresh.getTrangThai() == TrangThaiDatLich.CHO_THANH_TOAN
                            && Objects.equals(fresh.getOrderCodePayos(), expectedOrderCode)) {
                        fresh.setOrderCodePayos(null);
                        datLich1k1Repository.save(fresh);
                    }
                })
        );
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
        return syncPendingPayOsItems(
                pendingOrders,
                DonHang::getOrderCodePayos,
                DonHang::getTongTienThanhToan,
                DonHang::getMaDonHang,
                dh -> huyDonHangNeuConCho(dh.getId(), dh.getOrderCodePayos()),
                "đơn");
    }

    @Override
    public int dongBoCaHoc1k1ChoThanhToanHocVien(Long hocVienId) {
        if (hocVienId == null) {
            return 0;
        }
        return dongBoDanhSachCaHoc1k1(datLich1k1Repository
                .findTop5ByHocVienIdAndTrangThaiAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
                        hocVienId, TrangThaiDatLich.CHO_THANH_TOAN));
    }

    @Override
    public int dongBoCaHoc1k1ChoThanhToanGiaSu(Long giangVienId) {
        if (giangVienId == null) {
            return 0;
        }
        return dongBoDanhSachCaHoc1k1(datLich1k1Repository
                .findTop5ByGiangVienIdAndTrangThaiAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
                        giangVienId, TrangThaiDatLich.CHO_THANH_TOAN));
    }

    private int dongBoDanhSachCaHoc1k1(List<DatLich1k1> pendingSessions) {
        return syncPendingPayOsItems(
                pendingSessions,
                DatLich1k1::getOrderCodePayos,
                DatLich1k1::getHocPhiCaHoc,
                DatLich1k1::getMaDatLich,
                caHoc -> xoaOrderCode1k1NeuConCho(caHoc.getId(), caHoc.getOrderCodePayos()),
                "ca học 1-1");
    }

    private static BigDecimal resolveCoursePrice(KhoaHoc kh) {
        return (kh.getGiaKhuyenMai() != null && kh.getGiaKhuyenMai().compareTo(BigDecimal.ZERO) >= 0)
                ? kh.getGiaKhuyenMai()
                : (kh.getGiaGoc() != null ? kh.getGiaGoc() : BigDecimal.ZERO);
    }

    private void saveOrderItem(DonHang donHang, LoaiSanPhamDonHang loaiSanPham, Long sanPhamId, BigDecimal donGia) {
        ChiTietDonHang chiTiet = ChiTietDonHang.builder()
                .donHang(donHang)
                .loaiSanPham(loaiSanPham)
                .sanPhamId(sanPhamId)
                .donGia(donGia)
                .build();
        chiTietDonHangRepository.save(chiTiet);
        donHang.getDanhSachChiTiet().add(chiTiet);
    }

    private List<String> resolveItemTitles(List<ChiTietDonHang> danhSachChiTiet) {
        if (danhSachChiTiet == null || danhSachChiTiet.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = danhSachChiTiet.stream()
                .filter(ct -> ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO && ct.getSanPhamId() != null)
                .map(ChiTietDonHang::getSanPhamId)
                .distinct()
                .toList();
        List<Long> classIds = danhSachChiTiet.stream()
                .filter(ct -> ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU && ct.getSanPhamId() != null)
                .map(ChiTietDonHang::getSanPhamId)
                .distinct()
                .toList();

        Map<Long, String> courseTitles = courseIds.isEmpty() ? Map.of()
                : khoaHocRepository.findAllById(courseIds).stream()
                        .collect(Collectors.toMap(KhoaHoc::getId, KhoaHoc::getTieuDe, (a, b) -> a));
        Map<Long, String> classTitles = classIds.isEmpty() ? Map.of()
                : lopHocTrucTuyenRepository.findAllById(classIds).stream()
                        .collect(Collectors.toMap(LopHocTrucTuyen::getId, LopHocTrucTuyen::getTieuDeLop, (a, b) -> a));

        List<String> titles = new ArrayList<>();
        for (ChiTietDonHang ct : danhSachChiTiet) {
            if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                Optional.ofNullable(courseTitles.get(ct.getSanPhamId())).ifPresent(titles::add);
            } else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) {
                Optional.ofNullable(classTitles.get(ct.getSanPhamId())).ifPresent(titles::add);
            }
        }
        return titles;
    }

    private PaymentResultDto verifyPayOsOrderFromServer(
            Long orderCode,
            String maDonHang,
            BigDecimal soTien,
            List<String> items,
            String successMsg,
            String mismatchMsg,
            String activateFailMsg,
            String cancelMsg,
            String pendingMsg,
            Runnable onCancel) {
        PaymentLink linkInfo = payOsService.layThongTinThanhToan(orderCode);
        if (linkInfo != null && linkInfo.getStatus() != null) {
            String statusName = linkInfo.getStatus().name();
            if ("PAID".equalsIgnoreCase(statusName)) {
                long expectedVal = soTien != null ? soTien.longValue() : 0L;
                Long amountPaid = linkInfo.getAmountPaid();
                if (expectedVal > 0 && (amountPaid == null || amountPaid < expectedVal)) {
                    return buildFailureResult(maDonHang, "AMOUNT_MISMATCH", mismatchMsg, soTien);
                }
                boolean activated = payOsService.kichHoatDonHang(orderCode, String.valueOf(orderCode),
                        amountPaid != null ? amountPaid : expectedVal);
                if (!activated) {
                    return buildFailureResult(maDonHang, "ACTIVATION_FAILED", activateFailMsg, soTien);
                }
                return buildSuccessResult(maDonHang, String.valueOf(orderCode), soTien,
                        LocalDateTime.now(), items, successMsg);
            }
            if ("CANCELLED".equalsIgnoreCase(statusName) || "EXPIRED".equalsIgnoreCase(statusName)) {
                onCancel.run();
                return buildFailureResult(maDonHang, statusName.toUpperCase(), cancelMsg, soTien);
            }
        }
        return buildFailureResult(maDonHang, "PENDING", pendingMsg, soTien);
    }

    private static PaymentResultDto buildSuccessResult(
            String maDonHang,
            String maGiaoDich,
            BigDecimal soTien,
            LocalDateTime thoiGian,
            List<String> items,
            String message) {
        return PaymentResultDto.builder()
                .thanhCong(true)
                .maDonHang(maDonHang)
                .maGiaoDich(maGiaoDich)
                .soTien(soTien)
                .nganHang("VietQR / payOS")
                .thoiGianThanhToan(thoiGian)
                .danhSachKhoaHoc(items)
                .thongDiep(message)
                .build();
    }

    private static PaymentResultDto buildFailureResult(
            String maDonHang,
            String maLoi,
            String message,
            BigDecimal soTien) {
        return PaymentResultDto.builder()
                .thanhCong(false)
                .maDonHang(maDonHang)
                .maLoi(maLoi)
                .thongDiep(message)
                .soTien(soTien)
                .build();
    }

    private <T> int syncPendingPayOsItems(
            List<T> pendingItems,
            Function<T, Long> orderCodeFn,
            Function<T, BigDecimal> amountFn,
            Function<T, String> codeFn,
            Consumer<T> onCancel,
            String itemLabel) {
        int activated = 0;
        for (T item : pendingItems) {
            Long orderCode = orderCodeFn.apply(item);
            if (shouldSkipSync(orderCode)) {
                continue;
            }
            try {
                PaymentLink linkInfo = payOsService.layThongTinThanhToan(orderCode);
                if (linkInfo == null || linkInfo.getStatus() == null) {
                    continue;
                }
                String statusName = linkInfo.getStatus().name();
                if ("PAID".equalsIgnoreCase(statusName)) {
                    BigDecimal amount = amountFn.apply(item);
                    long expectedVal = amount != null ? amount.longValue() : 0L;
                    Long amountPaid = linkInfo.getAmountPaid();
                    if (expectedVal == 0 || (amountPaid != null && amountPaid >= expectedVal)) {
                        if (payOsService.kichHoatDonHang(orderCode, String.valueOf(orderCode),
                                amountPaid != null ? amountPaid : expectedVal)) {
                            activated++;
                        }
                    }
                } else if ("CANCELLED".equalsIgnoreCase(statusName) || "EXPIRED".equalsIgnoreCase(statusName)) {
                    onCancel.accept(item);
                }
            } catch (Exception e) {
                log.warn("Bỏ qua lỗi đối soát PayOS cho {} #{}: {}", itemLabel, codeFn.apply(item), e.getMessage());
            }
        }
        return activated;
    }
}
