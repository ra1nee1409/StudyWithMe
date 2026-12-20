package com.studywithme.service.impl;

import com.studywithme.config.PayOSConfig;
import com.studywithme.entity.*;
import com.studywithme.entity.enums.admin.LoaiGiaoDichVi;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.entity.enums.hocvien.TrangThaiThamGiaLop;
import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import com.studywithme.entity.enums.shared.LoaiThongBao;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import com.studywithme.repository.*;
import com.studywithme.service.DatLich1k1Service;
import com.studywithme.service.PayOsService;
import com.studywithme.service.ThongBaoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.payos.PayOS;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.v2.paymentRequests.PaymentLink;
import vn.payos.model.v2.paymentRequests.PaymentLinkItem;
import vn.payos.model.webhooks.ConfirmWebhookResponse;
import vn.payos.model.webhooks.WebhookData;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayOsServiceImpl implements PayOsService {

    private static final AtomicLong ORDER_CODE_SEQ = new AtomicLong(System.currentTimeMillis() % 10_000_000_000L);

    public static long nextOrderCode() {
        return ORDER_CODE_SEQ.updateAndGet(prev -> Math.max(prev + 1, System.currentTimeMillis() % 10_000_000_000L));
    }

    private final PayOS payOS;
    private final PayOSConfig payOSConfig;
    private final DonHangRepository donHangRepository;
    private final ChiTietDonHangRepository chiTietDonHangRepository;
    private final KhoaHocRepository khoaHocRepository;
    private final GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final DangKyLopHocRepository dangKyLopHocRepository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final LichSuViTienRepository lichSuViTienRepository;
    private final DatLich1k1Repository datLich1k1Repository;
    private final DatLich1k1Service datLich1k1Service;
    private final NguoiDungRepository nguoiDungRepository;
    private final ThongBaoService thongBaoService;
    private final com.studywithme.service.CauHinhHeThongService cauHinhHeThongService;

    @Override
    @Transactional
    public String taoLinkThanhToan(DonHang donHang, String baseUrl) {
        long orderCode = nextOrderCode();
        donHang.setOrderCodePayos(orderCode);
        donHangRepository.save(donHang);

        String description = "SWM Don " + donHang.getId();
        if (description.length() > 25) {
            description = description.substring(0, 25);
        }

        List<PaymentLinkItem> items = new ArrayList<>();
        List<ChiTietDonHang> danhSachChiTiet = chiTietDonHangRepository.findByDonHangId(donHang.getId());
        if (danhSachChiTiet == null || danhSachChiTiet.isEmpty()) {
            danhSachChiTiet = donHang.getDanhSachChiTiet() != null ? donHang.getDanhSachChiTiet() : Collections.emptyList();
        }

        for (ChiTietDonHang ct : danhSachChiTiet) {
            String tenSp = "Sản phẩm #" + ct.getSanPhamId();
            if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                KhoaHoc kh = khoaHocRepository.findById(ct.getSanPhamId()).orElse(null);
                if (kh != null && kh.getTieuDe() != null) {
                    tenSp = kh.getTieuDe();
                }
            } else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) {
                LopHocTrucTuyen lh = lopHocTrucTuyenRepository.findById(ct.getSanPhamId()).orElse(null);
                if (lh != null && lh.getTieuDeLop() != null) {
                    tenSp = lh.getTieuDeLop();
                }
            }
            if (tenSp.length() > 50) {
                tenSp = tenSp.substring(0, 47) + "...";
            }

            PaymentLinkItem item = PaymentLinkItem.builder()
                    .name(tenSp)
                    .quantity(1)
                    .price(ct.getDonGia() != null ? ct.getDonGia().longValue() : 0L)
                    .build();
            items.add(item);
        }

        // PayOS tự động gắn ?code=&id=&cancel=&status=&orderCode= vào returnUrl nên không nối sẵn orderCode tránh bị trùng param
        String returnUrl = (baseUrl != null ? baseUrl : "http://localhost:8080") + "/payment/payos-callback";
        String cancelUrl = (baseUrl != null ? baseUrl : "http://localhost:8080") + "/checkout?cancel=true";

        long totalAmount = donHang.getTongTienThanhToan() != null ? donHang.getTongTienThanhToan().longValue() : 0L;

        CreatePaymentLinkRequest request = CreatePaymentLinkRequest.builder()
                .orderCode(orderCode)
                .amount(totalAmount)
                .description(description)
                .returnUrl(returnUrl)
                .cancelUrl(cancelUrl)
                .items(items)
                .buyerName(donHang.getNguoiDung() != null ? donHang.getNguoiDung().getHoTen() : null)
                .buyerEmail(donHang.getNguoiDung() != null ? donHang.getNguoiDung().getEmail() : null)
                .build();

        log.info("Khởi tạo link thanh toán payOS cho đơn hàng #{} với orderCode: {}", donHang.getMaDonHang(), orderCode);
        CreatePaymentLinkResponse response = payOS.paymentRequests().create(request);

        if (response != null) {
            if (response.getPaymentLinkId() != null) {
                donHang.setMaGiaoDichPayos(response.getPaymentLinkId());
                donHangRepository.save(donHang);
            }
            return response.getCheckoutUrl();
        }

        throw new IllegalStateException("Không nhận được checkoutUrl từ payOS");
    }

    @Override
    public WebhookData xacThucWebhook(Object webhookBody) {
        if (payOSConfig.getChecksumKey() == null || payOSConfig.getChecksumKey().isBlank()) {
            throw new IllegalStateException("Chưa cấu hình payos.checksum-key, từ chối xác thực webhook PayOS.");
        }
        log.info("Xác thực Webhook payload từ payOS...");
        return payOS.webhooks().verify(webhookBody);
    }

    @Override
    @Transactional
    public boolean xuLyDonHangThanhCong(WebhookData webhookData) {
        if (webhookData == null || webhookData.getOrderCode() == null) {
            log.warn("Dữ liệu webhook không hợp lệ: null");
            return false;
        }
        if (webhookData.getCode() != null && !"00".equals(webhookData.getCode())) {
            log.warn("Webhook PayOS trả về mã không thành công: {}", webhookData.getCode());
            return false;
        }

        return kichHoatDonHang(
                webhookData.getOrderCode(),
                webhookData.getReference(),
                webhookData.getAmount()
        );
    }

    @Override
    @Transactional
    @CacheEvict(value = "top8KhoaHocNoiBat", allEntries = true)
    public boolean kichHoatDonHang(Long orderCode, String maGiaoDich, Long soTien) {
        if (orderCode == null) {
            log.warn("Không thể kích hoạt đơn hàng với orderCode null");
            return false;
        }

        DonHang donHang = donHangRepository.findByOrderCodePayosForUpdate(orderCode).orElse(null);
        if (donHang == null) {
            // WBS 1.1: Tự động tra cứu và kích hoạt ký quỹ cho ca học kèm 1-1 (DatLich1k1)
            DatLich1k1 caHoc = datLich1k1Repository.findByOrderCodePayosForUpdate(orderCode).orElse(null);
            if (caHoc != null) {
                log.info("Xử lý Webhook PayOS kích hoạt ký quỹ ca học 1-1 mã: {}, orderCode: {}", caHoc.getMaDatLich(), orderCode);
                if (caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY) {
                    log.info("Ca học 1-1 #{} đã được xử lý ký quỹ trước đó (Idempotency check).", caHoc.getMaDatLich());
                    return true;
                }
                if (caHoc.getTrangThai() != TrangThaiDatLich.CHO_THANH_TOAN) {
                    log.warn("Từ chối kích hoạt ký quỹ cho ca học 1-1 #{} ở trạng thái {}", caHoc.getMaDatLich(), caHoc.getTrangThai());
                    return false;
                }
                long expected1k1 = caHoc.getHocPhiCaHoc() != null
                        ? caHoc.getHocPhiCaHoc().setScale(0, RoundingMode.HALF_UP).longValue()
                        : 0L;
                if (expected1k1 <= 0 || soTien == null || soTien < expected1k1) {
                    log.warn("Số tiền thanh toán PayOS ({}) không khớp học phí ca 1-1 ({}) cho mã {}", soTien, expected1k1, caHoc.getMaDatLich());
                    return false;
                }
                if (maGiaoDich != null && !maGiaoDich.isBlank()) {
                    caHoc.setMaGiaoDichPayos(maGiaoDich);
                    datLich1k1Repository.save(caHoc);
                }
                datLich1k1Service.xacNhanThanhToanKyQuy(caHoc.getId());
                log.info("Kích hoạt ký quỹ ca học 1-1 #{} thành công qua PayOS Webhook!", caHoc.getMaDatLich());
                return true;
            }

            log.warn("Không tìm thấy đơn hàng hoặc ca học 1-1 với payOS orderCode: {}", orderCode);
            return false;
        }

        if (donHang.getTrangThaiThanhToan() == TrangThaiThanhToan.DA_THANH_TOAN) {
            log.info("Đơn hàng #{} đã được xử lý thanh toán trước đó (Idempotency check).", donHang.getMaDonHang());
            return true;
        }
        if (donHang.getTrangThaiThanhToan() != TrangThaiThanhToan.CHO_THANH_TOAN) {
            log.warn("Từ chối kích hoạt đơn hàng #{} ở trạng thái {}", donHang.getMaDonHang(), donHang.getTrangThaiThanhToan());
            return false;
        }
        long expectedOrderAmount = donHang.getTongTienThanhToan() != null ? donHang.getTongTienThanhToan().longValue() : 0L;
        if (expectedOrderAmount > 0 && (soTien == null || soTien < expectedOrderAmount)) {
            log.warn("Số tiền thanh toán PayOS ({}) nhỏ hơn tổng đơn hàng ({}) cho mã #{}", soTien, expectedOrderAmount, donHang.getMaDonHang());
            return false;
        }

        // Cập nhật trạng thái đơn hàng
        donHang.setTrangThaiThanhToan(TrangThaiThanhToan.DA_THANH_TOAN);
        donHang.setNgayThanhToan(LocalDateTime.now());
        if (maGiaoDich != null && !maGiaoDich.isBlank()) {
            donHang.setMaGiaoDichPayos(maGiaoDich);
        } else if (donHang.getMaGiaoDichPayos() == null) {
            donHang.setMaGiaoDichPayos(String.valueOf(orderCode));
        }
        donHangRepository.save(donHang);

        // Kích hoạt khóa học cho học viên & cộng ví giảng viên theo tỷ lệ cấu hình
        NguoiDung hocVien = donHang.getNguoiDung();
        List<ChiTietDonHang> danhSachChiTiet = chiTietDonHangRepository.findByDonHangId(donHang.getId());
        if (danhSachChiTiet == null || danhSachChiTiet.isEmpty()) {
            danhSachChiTiet = donHang.getDanhSachChiTiet() != null ? donHang.getDanhSachChiTiet() : Collections.emptyList();
        }

        BigDecimal tyLeSan = cauHinhHeThongService.layTyLeHoaHongSan();
        BigDecimal heSoSan = cauHinhHeThongService.layHeSoHoaHongSan();
        BigDecimal tyLeGv = BigDecimal.valueOf(100).subtract(tyLeSan);

        // Khóa ví các giảng viên theo thứ tự ID tăng dần để tránh deadlock khi nhiều đơn có nhiều giảng viên cùng lúc
        Map<Long, KhoaHoc> courseMap = new HashMap<>();
        Map<Long, LopHocTrucTuyen> classMap = new HashMap<>();
        TreeSet<Long> tutorIdsToLock = new TreeSet<>();
        for (ChiTietDonHang ct : danhSachChiTiet) {
            if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO && ct.getSanPhamId() != null) {
                khoaHocRepository.findById(ct.getSanPhamId()).ifPresent(kh -> {
                    courseMap.put(kh.getId(), kh);
                    if (kh.getGiangVien() != null) tutorIdsToLock.add(kh.getGiangVien().getId());
                });
            } else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU && ct.getSanPhamId() != null) {
                lopHocTrucTuyenRepository.findByIdForUpdate(ct.getSanPhamId()).ifPresent(lh -> {
                    classMap.put(lh.getId(), lh);
                    if (lh.getGiangVien() != null) tutorIdsToLock.add(lh.getGiangVien().getId());
                });
            }
        }
        Map<Long, HoSoGiangVien> lockedTutors = new HashMap<>();
        for (Long gvId : tutorIdsToLock) {
            hoSoGiangVienRepository.findByIdForUpdate(gvId).ifPresent(gv -> lockedTutors.put(gvId, gv));
        }

        BigDecimal tongTienHoanHocVien = BigDecimal.ZERO;
        List<String> lyDoHoan = new ArrayList<>();

        for (ChiTietDonHang ct : danhSachChiTiet) {
            BigDecimal donGia = ct.getDonGia() != null ? ct.getDonGia() : BigDecimal.ZERO;
            if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                KhoaHoc kh = courseMap.get(ct.getSanPhamId());
                if (kh == null) {
                    continue;
                }
                if (ghiDanhKhoaHocRepository.existsByNguoiDungIdAndKhoaHocId(hocVien.getId(), kh.getId())) {
                    if (donGia.compareTo(BigDecimal.ZERO) > 0) {
                        tongTienHoanHocVien = tongTienHoanHocVien.add(donGia);
                        lyDoHoan.add("đã sở hữu khóa học '" + kh.getTieuDe() + "'");
                    }
                    continue;
                }
                GhiDanhKhoaHoc ghiDanh = GhiDanhKhoaHoc.builder()
                        .nguoiDung(hocVien)
                        .khoaHoc(kh)
                        .donHang(donHang)
                        .phanTramTienDo(0)
                        .build();
                ghiDanhKhoaHocRepository.save(ghiDanh);

                kh.setSoHocVien(kh.getSoHocVien() != null ? kh.getSoHocVien() + 1 : 1);
                khoaHocRepository.save(kh);

                if (kh.getGiangVien() != null && donGia.compareTo(BigDecimal.ZERO) > 0) {
                    HoSoGiangVien gv = lockedTutors.get(kh.getGiangVien().getId());
                    if (gv != null) {
                        congViGiangVien(gv, donGia, heSoSan, tyLeGv, LoaiGiaoDichVi.TIEN_BAN_KHOA_HOC, donHang.getId(),
                                "Thu nhập " + tyLeGv + "% bán khóa học (payOS): " + kh.getTieuDe() + " (Đơn #" + donHang.getMaDonHang() + ")");
                    }
                }
            } else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) {
                LopHocTrucTuyen lh = classMap.get(ct.getSanPhamId());
                if (lh == null) {
                    continue;
                }
                boolean daDangKy = dangKyLopHocRepository.existsByHocVienIdAndLopHocId(hocVien.getId(), lh.getId());
                boolean daDuSiSo = lh.getSiSoToiDa() != null && lh.getSiSoToiDa() > 0
                        && dangKyLopHocRepository.countByLopHocId(lh.getId()) >= lh.getSiSoToiDa();
                if (daDangKy || daDuSiSo) {
                    if (donGia.compareTo(BigDecimal.ZERO) > 0) {
                        tongTienHoanHocVien = tongTienHoanHocVien.add(donGia);
                        lyDoHoan.add(daDangKy
                                ? "đã đăng ký lớp '" + lh.getTieuDeLop() + "'"
                                : "lớp '" + lh.getTieuDeLop() + "' vừa đủ sĩ số");
                    }
                    continue;
                }
                DangKyLopHoc dangKy = DangKyLopHoc.builder()
                        .hocVien(hocVien)
                        .lopHoc(lh)
                        .donHang(donHang)
                        .trangThaiThamGia(TrangThaiThamGiaLop.DA_XAC_NHAN)
                        .build();
                dangKyLopHocRepository.save(dangKy);

                if (lh.getGiangVien() != null && donGia.compareTo(BigDecimal.ZERO) > 0) {
                    HoSoGiangVien gv = lockedTutors.get(lh.getGiangVien().getId());
                    if (gv != null) {
                        congViGiangVien(gv, donGia, heSoSan, tyLeGv, LoaiGiaoDichVi.TIEN_BAN_LOP_HOC, donHang.getId(),
                                "Thu nhập " + tyLeGv + "% lớp học gia sư (payOS): " + lh.getTieuDeLop() + " (Đơn #" + donHang.getMaDonHang() + ")");
                    }
                }
            }
        }

        if (tongTienHoanHocVien.compareTo(BigDecimal.ZERO) > 0 && hocVien != null) {
            NguoiDung lockedHocVien = nguoiDungRepository.findByIdForUpdate(hocVien.getId()).orElse(hocVien);
            BigDecimal viCu = lockedHocVien.getSoDuVi() != null ? lockedHocVien.getSoDuVi() : BigDecimal.ZERO;
            lockedHocVien.setSoDuVi(viCu.add(tongTienHoanHocVien));
            nguoiDungRepository.save(lockedHocVien);
            log.warn("Hoàn tự động {} VND vào ví học viên ID {} từ đơn #{} do: {}",
                    tongTienHoanHocVien, lockedHocVien.getId(), donHang.getMaDonHang(), String.join("; ", lyDoHoan));
            try {
                thongBaoService.taoThongBao(
                        lockedHocVien.getId(),
                        "Hoàn tiền tự động vào ví StudyWithMe",
                        "Hệ thống đã hoàn " + tongTienHoanHocVien.toPlainString() + "đ từ đơn #" + donHang.getMaDonHang()
                                + " vào ví của bạn do: " + String.join("; ", lyDoHoan) + ".",
                        LoaiThongBao.HE_THONG,
                        "/student/orders");
            } catch (Exception e) {
                log.warn("Không gửi được thông báo hoàn tiền đơn #{}: {}", donHang.getMaDonHang(), e.getMessage());
            }
        }

        log.info("Đã kích hoạt dịch vụ và cộng ví giảng viên thành công cho đơn #{}", donHang.getMaDonHang());
        return true;
    }

    private void congViGiangVien(HoSoGiangVien gv, BigDecimal donGia, BigDecimal heSoSan, BigDecimal tyLeGv,
                                 LoaiGiaoDichVi loaiGiaoDich, Long maThamChieu, String moTa) {
        BigDecimal phiSan = donGia.multiply(heSoSan).setScale(2, RoundingMode.HALF_UP);
        BigDecimal tienGiangVien = donGia.subtract(phiSan);
        BigDecimal soDuTruoc = gv.getSoDuVi() != null ? gv.getSoDuVi() : BigDecimal.ZERO;
        BigDecimal soDuSau = soDuTruoc.add(tienGiangVien);

        gv.setSoDuVi(soDuSau);
        hoSoGiangVienRepository.save(gv);

        LichSuViTien ls = LichSuViTien.builder()
                .giangVien(gv)
                .soTienBienDong(tienGiangVien)
                .soDuTruoc(soDuTruoc)
                .soDuSau(soDuSau)
                .loaiGiaoDich(loaiGiaoDich)
                .maThamChieu(maThamChieu)
                .moTaGiaoDich(moTa)
                .build();
        lichSuViTienRepository.save(ls);
    }

    @Override
    public PaymentLink layThongTinThanhToan(Long orderCode) {
        if (orderCode == null) return null;
        try {
            return payOS.paymentRequests().get(orderCode);
        } catch (Exception e) {
            log.error("Lỗi lấy thông tin payment link từ payOS: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public PaymentLink huyLinkThanhToan(Long orderCode, String lyDoHuy) {
        if (orderCode == null) return null;
        try {
            return payOS.paymentRequests().cancel(orderCode, lyDoHuy != null ? lyDoHuy : "Hủy giao dịch theo yêu cầu");
        } catch (Exception e) {
            log.error("Lỗi khi hủy payment link trên payOS: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public String dangKyWebhook(String webhookUrl) {
        try {
            log.info("Đăng ký Webhook URL với payOS: {}", webhookUrl);
            ConfirmWebhookResponse response = payOS.webhooks().confirm(webhookUrl);
            return response != null ? response.getWebhookUrl() : webhookUrl;
        } catch (Exception e) {
            log.error("Lỗi khi đăng ký webhook URL với payOS: {}", e.getMessage());
            throw new RuntimeException("Không thể xác nhận webhook URL với payOS: " + e.getMessage(), e);
        }
    }
}
