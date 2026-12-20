package com.studywithme.controller.web;

import com.studywithme.dto.cart.CheckoutRequest;
import com.studywithme.dto.cart.PaymentResultDto;
import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.DonHang;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.admin.TrangThaiKhoaHoc;
import com.studywithme.entity.enums.giaovien.TrangThaiLopHoc;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.DonHangRepository;
import com.studywithme.repository.KhoaHocRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.service.DatLich1k1Service;
import com.studywithme.service.PayOsService;
import com.studywithme.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.payos.model.v2.paymentRequests.PaymentLink;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
@Slf4j
public class PaymentWebController {

    private final PaymentService paymentService;
    private final PayOsService payOsService;
    private final KhoaHocRepository khoaHocRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final DatLich1k1Service datLich1k1Service;
    private final DatLich1k1Repository datLich1k1Repository;
    private final DonHangRepository donHangRepository;

    @Value("${app.payment.demo-enabled:false}")
    private boolean demoPaymentEnabled;

    @Value("${app.base-url:http://localhost:8080}")
    private String appBaseUrl;

    private Optional<NguoiDung> getUserFromPrincipal(Principal principal) {
        if (principal == null)
            return Optional.empty();
        return nguoiDungRepository.findByEmail(principal.getName());
    }

    /**
     * Trang giỏ hàng
     */
    @GetMapping("/cart")
    public String viewCart(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = getUserFromPrincipal(principal);
        model.addAttribute("currentUser", userOpt.orElse(null));
        model.addAttribute("isLoggedIn", userOpt.isPresent());
        return "cart/index";
    }

    /**
     * Trang thanh toán đơn hàng (Checkout)
     */
    @GetMapping("/checkout")
    public String checkout(@RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String courseIds,
            @RequestParam(required = false) Long classId,
            @RequestParam(required = false) String classIds,
            @RequestParam(required = false) Boolean cancel,
            Model model,
            Principal principal) {
        Optional<NguoiDung> userOpt = getUserFromPrincipal(principal);

        List<KhoaHoc> items = new ArrayList<>();
        Set<Long> idsToFetch = parseIdParams(courseId, courseIds);
        if (!idsToFetch.isEmpty()) {
            items = khoaHocRepository.findAllById(idsToFetch).stream()
                    .filter(kh -> kh.getTrangThai() == TrangThaiKhoaHoc.DA_XUAT_BAN)
                    .toList();
        }

        List<LopHocTrucTuyen> classItems = new ArrayList<>();
        Set<Long> classIdsToFetch = parseIdParams(classId, classIds);
        if (!classIdsToFetch.isEmpty()) {
            classItems = lopHocTrucTuyenRepository.findAllById(classIdsToFetch).stream()
                    .filter(lh -> lh.getTrangThai() == TrangThaiLopHoc.DANG_MO_DANG_KY)
                    .toList();
        }

        java.math.BigDecimal tongTien = java.math.BigDecimal.ZERO;
        for (KhoaHoc kh : items) {
            java.math.BigDecimal gia = (kh.getGiaKhuyenMai() != null
                    && kh.getGiaKhuyenMai().compareTo(java.math.BigDecimal.ZERO) >= 0)
                            ? kh.getGiaKhuyenMai()
                            : (kh.getGiaGoc() != null ? kh.getGiaGoc() : java.math.BigDecimal.ZERO);
            tongTien = tongTien.add(gia);
        }
        for (LopHocTrucTuyen lh : classItems) {
            java.math.BigDecimal gia = lh.getHocPhiMoiHocVien() != null ? lh.getHocPhiMoiHocVien() : java.math.BigDecimal.ZERO;
            tongTien = tongTien.add(gia);
        }

        model.addAttribute("currentUser", userOpt.orElse(null));
        model.addAttribute("isLoggedIn", userOpt.isPresent());
        boolean isTutorBlocked = userOpt.isPresent() && userOpt.get().getDanhSachVaiTro() != null
                && userOpt.get().getDanhSachVaiTro().stream()
                        .anyMatch(v -> v.getTenVaiTro() == com.studywithme.entity.enums.shared.VaiTroName.ROLE_GIANG_VIEN);
        model.addAttribute("isTutorBlocked", isTutorBlocked);
        if (isTutorBlocked) {
            model.addAttribute("errorMessage", "Tài khoản giảng viên không được phép mua khóa học hoặc lớp học trực tuyến.");
        }
        model.addAttribute("items", items);
        model.addAttribute("classItems", classItems);
        model.addAttribute("tongTien", tongTien);
        model.addAttribute("buyNowCourse", items.isEmpty() ? null : items.get(0));
        model.addAttribute("selectedCourseId", courseId);
        model.addAttribute("selectedClassId", classId);

        if (Boolean.TRUE.equals(cancel)) {
            model.addAttribute("cancelledMessage",
                    "Bạn đã hủy giao dịch trên cổng thanh toán. Bạn có thể kiểm tra lại thông tin và thanh toán lại khi sẵn sàng.");
        }

        return "checkout/index";
    }

    private Set<Long> parseIdParams(Long singleId, String csvIds) {
        Set<Long> ids = new HashSet<>();
        if (singleId != null) {
            ids.add(singleId);
        }
        if (csvIds != null && !csvIds.isBlank()) {
            for (String part : csvIds.split(",")) {
                try {
                    ids.add(Long.parseLong(part.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return ids;
    }

    /**
     * Xử lý gửi thanh toán chuyển tiếp sang cổng VietQR payOS
     */
    @PostMapping("/checkout/payos")
    public String processPayOsCheckout(@RequestParam(name = "courseIds", required = false) List<Long> courseIds,
            @RequestParam(name = "classIds", required = false) List<Long> classIds,
            @RequestParam(name = "ghiChu", required = false) String ghiChu,
            Principal principal,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        boolean hasCourses = courseIds != null && !courseIds.isEmpty();
        boolean hasClasses = classIds != null && !classIds.isEmpty();
        if (!hasCourses && !hasClasses) {
            redirectAttributes.addFlashAttribute("errorMessage", "Vui lòng chọn ít nhất 1 khóa học hoặc lớp học trực tuyến để thanh toán.");
            return "redirect:/cart";
        }

        Optional<NguoiDung> userOpt = getUserFromPrincipal(principal);
        if (userOpt.isEmpty()) {
            List<String> queryParts = new ArrayList<>();
            if (hasCourses) {
                queryParts.add(courseIds.size() == 1
                        ? "courseId=" + courseIds.get(0)
                        : "courseIds=" + courseIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
            }
            if (hasClasses) {
                queryParts.add(classIds.size() == 1
                        ? "classId=" + classIds.get(0)
                        : "classIds=" + classIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
            }
            String target = "/checkout?" + String.join("&", queryParts);
            return "redirect:/login?redirect=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
        }

        NguoiDung user = userOpt.get();
        String baseUrl = getBaseUrl(request);

        CheckoutRequest checkoutReq = new CheckoutRequest();
        checkoutReq.setCourseIds(hasCourses ? courseIds : Collections.emptyList());
        checkoutReq.setClassIds(hasClasses ? classIds : Collections.emptyList());
        checkoutReq.setPaymentMethod("PAYOS");
        checkoutReq.setGhiChu(ghiChu);

        try {
            Map<String, String> result = paymentService.taoDonHangVaLayUrlPayOs(checkoutReq, user, baseUrl);
            String paymentUrl = result.get("paymentUrl");
            return "redirect:" + paymentUrl;
        } catch (Exception e) {
            log.error("Lỗi khi tạo đơn hàng payOS", e);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Đã xảy ra lỗi khi tạo liên kết thanh toán payOS: " + e.getMessage());
            if (!hasCourses && hasClasses && classIds.size() == 1) {
                return "redirect:/checkout?classId=" + classIds.get(0);
            }
            return "redirect:/checkout";
        }
    }

    /**
     * Nhận kết quả callback từ payOS chuyển hướng về.
     * Lưu ý: PayOS luôn tự gắn ?code=00&id=<hex-paymentLinkId>&cancel=false&status=PAID&orderCode=<long>,
     * nên phải nhận dạng List<String>/String để tránh lỗi HTTP 400 do param id (hex) hoặc orderCode bị trùng.
     */
    @GetMapping("/payment/payos-callback")
    public String payosCallback(@RequestParam(name = "orderCode", required = false) List<String> orderCodeParams,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "cancel", required = false) String cancelParam,
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "bookingId", required = false) Long bookingId,
            @RequestParam(name = "id", required = false) List<String> idParams,
            Model model,
            Principal principal,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        Long orderCode = parseFirstLong(orderCodeParams);
        Long id = bookingId != null ? bookingId : parseFirstLong(idParams);
        boolean cancel = "true".equalsIgnoreCase(cancelParam);
        log.info("Nhận callback từ payOS: orderCode={}, status={}, cancel={}, type={}, id={}", orderCode, status,
                cancel, type, id);

        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_QUAN_TRI".equals(a.getAuthority()));

        // Xử lý riêng cho ca học 1-1 ký quỹ
        if ("1k1".equalsIgnoreCase(type)) {
            if (cancel) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Bạn đã hủy thao tác thanh toán ký quỹ ca học 1-1.");
                return "redirect:/student/ca-hoc";
            }
            try {
                DatLich1k1 caHoc = id != null
                        ? datLich1k1Repository.findById(id).orElse(null)
                        : (orderCode != null ? datLich1k1Repository.findByOrderCodePayos(orderCode).orElse(null) : null);
                if (caHoc == null) {
                    redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy thông tin ca học 1-1.");
                    return "redirect:/student/ca-hoc";
                }
                if (caHoc.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY) {
                    redirectAttributes.addFlashAttribute("successMessage",
                            "Thanh toán ký quỹ ca học 1-1 thành công! Sàn StudyWithMe đang giữ bảo đảm học phí của bạn.");
                    return "redirect:/student/ca-hoc";
                }
                Long savedOrderCode = caHoc.getOrderCodePayos();
                if (orderCode != null && savedOrderCode != null && !orderCode.equals(savedOrderCode)) {
                    log.warn("Phát hiện orderCode callback ({}) không khớp với ca học #{} ({})",
                            orderCode, caHoc.getId(), savedOrderCode);
                    redirectAttributes.addFlashAttribute("errorMessage",
                            "Mã giao dịch thanh toán không khớp với ca học này.");
                    return "redirect:/student/ca-hoc";
                }
                Long lookupCode = savedOrderCode;
                boolean verifiedPaid = false;
                Long verifiedAmount = null;
                if (lookupCode != null) {
                    PaymentLink linkInfo = payOsService.layThongTinThanhToan(lookupCode);
                    long expected = caHoc.getHocPhiCaHoc() != null
                            ? caHoc.getHocPhiCaHoc().setScale(0, java.math.RoundingMode.HALF_UP).longValue()
                            : 0L;
                    if (linkInfo != null && linkInfo.getStatus() != null
                            && "PAID".equalsIgnoreCase(linkInfo.getStatus().name())
                            && expected > 0 && linkInfo.getAmountPaid() != null && linkInfo.getAmountPaid() >= expected) {
                        verifiedPaid = true;
                        verifiedAmount = linkInfo.getAmountPaid();
                    }
                }
                boolean isBookingOwner = principal != null && caHoc.getHocVien() != null
                        && caHoc.getHocVien().getEmail() != null
                        && caHoc.getHocVien().getEmail().equalsIgnoreCase(principal.getName());
                if (!verifiedPaid) {
                    if (!demoPaymentEnabled || (!isBookingOwner && !isAdmin)) {
                        redirectAttributes.addFlashAttribute("errorMessage",
                                "Giao dịch thanh toán ký quỹ chưa được xác nhận hoàn tất từ PayOS. Vui lòng kiểm tra lại sau giây lát.");
                        return "redirect:/student/ca-hoc";
                    }
                    // Chế độ demo hợp lệ của chính chủ/Admin: kích hoạt trong transaction khóa dòng, không save bản detached cũ
                    datLich1k1Service.xacNhanThanhToanKyQuy(caHoc.getId());
                } else {
                    boolean activated = payOsService.kichHoatDonHang(lookupCode, String.valueOf(lookupCode), verifiedAmount);
                    if (!activated) {
                        redirectAttributes.addFlashAttribute("errorMessage",
                                "Không thể kích hoạt ký quỹ ca học (ca học có thể đã bị hủy hoặc thay đổi trạng thái).");
                        return "redirect:/student/ca-hoc";
                    }
                }
                redirectAttributes.addFlashAttribute("successMessage",
                        "Thanh toán ký quỹ ca học 1-1 thành công! Sàn StudyWithMe đang giữ bảo đảm học phí của bạn.");
            } catch (Exception e) {
                log.error("Lỗi xác nhận ký quỹ ca học 1-1: {}", e.getMessage());
                redirectAttributes.addFlashAttribute("errorMessage", "Lỗi xác nhận ký quỹ: " + e.getMessage());
            }
            return "redirect:/student/ca-hoc";
        }

        PaymentResultDto result = paymentService.xuLyPayOsCallback(orderCode);

        Optional<NguoiDung> userOpt = getUserFromPrincipal(principal);
        // Ẩn chi tiết nhạy cảm nếu người truy cập không phải chủ đơn hàng hoặc Quản trị viên
        if (orderCode != null && !isAdmin) {
            DonHang donHang = donHangRepository.findByOrderCodePayos(orderCode).orElse(null);
            if (donHang != null) {
                String ownerEmail = donHang.getNguoiDung() != null ? donHang.getNguoiDung().getEmail() : null;
                boolean isOwner = principal != null && ownerEmail != null && ownerEmail.equalsIgnoreCase(principal.getName());
                if (!isOwner) {
                    result = PaymentResultDto.builder()
                            .thanhCong(result.isThanhCong())
                            .maLoi(result.getMaLoi())
                            .thongDiep(result.isThanhCong()
                                    ? "Thanh toán đã được ghi nhận. Vui lòng đăng nhập bằng tài khoản đặt hàng để xem chi tiết."
                                    : result.getThongDiep())
                            .danhSachKhoaHoc(List.of())
                            .build();
                }
            }
        }
        model.addAttribute("result", result);
        model.addAttribute("currentUser", userOpt.orElse(null));
        model.addAttribute("isLoggedIn", userOpt.isPresent());
        model.addAttribute("demoPaymentEnabled", demoPaymentEnabled);

        return "checkout/result";
    }

    private Long parseFirstLong(List<String> values) {
        if (values == null) {
            return null;
        }
        for (String val : values) {
            if (val == null || val.isBlank()) {
                continue;
            }
            for (String part : val.split(",")) {
                try {
                    return Long.parseLong(part.trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

    private String getBaseUrl(HttpServletRequest request) {
        return appBaseUrl != null && !appBaseUrl.isBlank()
                ? appBaseUrl.replaceAll("/+$", "")
                : "http://localhost:8080";
    }
}
