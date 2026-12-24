package com.studywithme.controller.web;

import com.studywithme.dto.response.PhongHocDto;
import com.studywithme.dto.tutor.DatLich1k1Dto;
import com.studywithme.dto.user.CapNhatHoSoRequest;
import com.studywithme.dto.user.DoiMatKhauRequest;
import com.studywithme.entity.ChiTietDonHang;
import com.studywithme.entity.DangKyLopHoc;
import com.studywithme.entity.DanhSachYeuThich;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.DonHang;
import com.studywithme.entity.GhiDanhKhoaHoc;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.DanhSachYeuThichRepository;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.DonHangRepository;
import com.studywithme.repository.GhiDanhKhoaHocRepository;
import com.studywithme.repository.KhoaHocRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.service.DatLich1k1Service;
import com.studywithme.service.PaymentService;
import com.studywithme.service.FileStorageService;
import com.studywithme.service.ProfileService;
import com.studywithme.service.StudentLearningService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/student")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class StudentWebController {

    private final NguoiDungRepository nguoiDungRepository;
    private final DangKyLopHocRepository dangKyLopHocRepository;
    private final DonHangRepository donHangRepository;
    private final GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository;
    private final DanhSachYeuThichRepository danhSachYeuThichRepository;
    private final StudentLearningService studentLearningService;
    private final ProfileService profileService;
    private final FileStorageService fileStorageService;
    private final DatLich1k1Service datLich1k1Service;
    private final DatLich1k1Repository datLich1k1Repository;
    private final KhoaHocRepository khoaHocRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final com.studywithme.repository.HoSoGiangVienRepository hoSoGiangVienRepository;
    private final PaymentService paymentService;
    private final com.studywithme.security.JwtTokenProvider jwtTokenProvider;

    // Tái sử dụng currentUser đã nạp ở loadStudentCommonData để tránh truy vấn findByEmail lần 2 trên cùng request
    private Optional<NguoiDung> resolveCurrentUser(Model model, Principal principal) {
        Object attr = model.getAttribute("currentUser");
        if (attr instanceof NguoiDung user) {
            return Optional.of(user);
        }
        return principal != null ? nguoiDungRepository.findByEmail(principal.getName()) : Optional.empty();
    }

    @ModelAttribute
    public void loadStudentCommonData(Model model, Principal principal, HttpServletRequest request) {
        // Bỏ qua 5 truy vấn đếm sidebar trên các request POST (chỉ redirect, không render layout)
        if (request != null && !"GET".equalsIgnoreCase(request.getMethod())) {
            return;
        }
        String studentName = "Học viên";
        String studentEmail = "";
        long soLopDangHoc = 0;
        long soKhoaHocDangHoc = 0;
        long soYeuThich = 0;
        long soCaHoc1k1 = 0;
        NguoiDung currentUser = null;

        if (principal != null) {
            Optional<NguoiDung> userOpt = nguoiDungRepository.findByEmail(principal.getName());
            if (userOpt.isPresent()) {
                currentUser = userOpt.get();
                studentName = (currentUser.getHoTen() != null && !currentUser.getHoTen().isBlank())
                        ? currentUser.getHoTen()
                        : currentUser.getEmail();
                studentEmail = currentUser.getEmail();
                soLopDangHoc = dangKyLopHocRepository.countByHocVienId(currentUser.getId());
                soKhoaHocDangHoc = ghiDanhKhoaHocRepository.countByNguoiDungId(currentUser.getId());
                soYeuThich = danhSachYeuThichRepository.countByNguoiDungId(currentUser.getId());
                soCaHoc1k1 = datLich1k1Repository.countByHocVienId(currentUser.getId());
            } else {
                studentName = principal.getName();
                studentEmail = principal.getName();
            }
        }

        model.addAttribute("studentName", studentName);
        model.addAttribute("studentEmail", studentEmail);
        model.addAttribute("soLopDangHoc", soLopDangHoc);
        model.addAttribute("soKhoaHocDangHoc", soKhoaHocDangHoc);
        model.addAttribute("soYeuThich", soYeuThich);
        model.addAttribute("soCaHoc1k1", soCaHoc1k1);
        model.addAttribute("currentUser", currentUser);
    }

    private void syncPendingPayOsOrdersIfAny(Optional<NguoiDung> userOpt, Model model) {
        userOpt.ifPresent(u -> {
            if (paymentService.dongBoDonHangChoThanhToan(u.getId()) > 0) {
                model.addAttribute("soKhoaHocDangHoc", ghiDanhKhoaHocRepository.countByNguoiDungId(u.getId()));
                model.addAttribute("soLopDangHoc", dangKyLopHocRepository.countByHocVienId(u.getId()));
            }
        });
    }

    private void syncPendingPayOs1k1IfAny(Optional<NguoiDung> userOpt, Model model) {
        userOpt.ifPresent(u -> {
            if (paymentService.dongBoCaHoc1k1ChoThanhToanHocVien(u.getId()) > 0) {
                model.addAttribute("soCaHoc1k1", datLich1k1Repository.countByHocVienId(u.getId()));
            }
        });
    }

    @GetMapping({"", "/", "/dashboard"})
    public String dashboard(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        syncPendingPayOsOrdersIfAny(userOpt, model);
        syncPendingPayOs1k1IfAny(userOpt, model);
        model.addAttribute("danhSachDangKy", userOpt.map(u -> dangKyLopHocRepository.findByHocVienId(u.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachGhiDanh", userOpt.map(u -> ghiDanhKhoaHocRepository.findByNguoiDungIdOrderByNgayGhiDanhDesc(u.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachCaHoc1k1", userOpt.map(u -> datLich1k1Service.layDanhSachCaHocCuaHocVien(u.getId())).orElseGet(ArrayList::new));
        return "student/dashboard";
    }

    @GetMapping({"/khoa-hoc", "/courses"})
    public String courses(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        syncPendingPayOsOrdersIfAny(userOpt, model);
        model.addAttribute("danhSachGhiDanh", userOpt.map(u -> ghiDanhKhoaHocRepository.findByNguoiDungIdOrderByNgayGhiDanhDesc(u.getId())).orElseGet(ArrayList::new));
        return "student/courses";
    }

    @GetMapping({"/lop-hoc", "/classes"})
    public String classes(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        syncPendingPayOsOrdersIfAny(userOpt, model);
        syncPendingPayOs1k1IfAny(userOpt, model);
        model.addAttribute("danhSachDangKy", userOpt.map(u -> dangKyLopHocRepository.findByHocVienId(u.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachCaHoc1k1", userOpt.map(u -> datLich1k1Service.layDanhSachCaHocCuaHocVien(u.getId())).orElseGet(ArrayList::new));
        return "student/classes";
    }

    @GetMapping({"/lich-hoc", "/schedule"})
    public String schedule(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        syncPendingPayOs1k1IfAny(userOpt, model);
        model.addAttribute("danhSachDangKy", userOpt.map(u -> dangKyLopHocRepository.findByHocVienId(u.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachCaHoc1k1", userOpt.map(u -> datLich1k1Service.layDanhSachCaHocCuaHocVien(u.getId())).orElseGet(ArrayList::new));
        return "student/schedule";
    }

    /**
     * WBS 3.1: Quản lý danh sách ca học kèm 1-1 của Học viên
     */
    @GetMapping({"/ca-hoc", "/bookings"})
    public String caHoc1k1(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }
        syncPendingPayOs1k1IfAny(userOpt, model);
        List<DatLich1k1Dto> danhSachCaHoc = datLich1k1Service.layDanhSachCaHocCuaHocVien(userOpt.get().getId());

        long choXacNhan = 0, choThanhToan = 0, daKyQuy = 0, hoanThanh = 0;
        for (DatLich1k1Dto c : danhSachCaHoc) {
            if (c.getTrangThai() == TrangThaiDatLich.CHO_XAC_NHAN) choXacNhan++;
            else if (c.getTrangThai() == TrangThaiDatLich.CHO_THANH_TOAN) choThanhToan++;
            else if (c.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY || c.getTrangThai() == TrangThaiDatLich.DANG_DIEN_RA) daKyQuy++;
            else if (c.getTrangThai() == TrangThaiDatLich.HOAN_THANH) hoanThanh++;
        }

        model.addAttribute("danhSachCaHoc", danhSachCaHoc);
        model.addAttribute("tongCaHoc", (long) danhSachCaHoc.size());
        model.addAttribute("choXacNhan", choXacNhan);
        model.addAttribute("choThanhToan", choThanhToan);
        model.addAttribute("daKyQuy", daKyQuy);
        model.addAttribute("hoanThanh", hoanThanh);

        return "student/ca-hoc";
    }

    @GetMapping({"/gia-su", "/tutors"})
    public String tutors(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        syncPendingPayOs1k1IfAny(userOpt, model);
        model.addAttribute("danhSachDangKy", userOpt.map(u -> dangKyLopHocRepository.findByHocVienId(u.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachCaHoc1k1", userOpt.map(u -> datLich1k1Service.layDanhSachCaHocCuaHocVien(u.getId())).orElseGet(ArrayList::new));
        return "student/tutors";
    }

    @GetMapping({"/don-hang", "/orders"})
    public String orders(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        syncPendingPayOsOrdersIfAny(userOpt, model);
        syncPendingPayOs1k1IfAny(userOpt, model);
        List<DonHang> danhSachDonHang = userOpt
                .map(u -> donHangRepository.findByNguoiDungIdOrderByNgayTaoDonDesc(u.getId()))
                .orElseGet(ArrayList::new);
        java.util.Set<Long> courseIds = new java.util.HashSet<>();
        java.util.Set<Long> classIds = new java.util.HashSet<>();
        for (DonHang dh : danhSachDonHang) {
            if (dh.getDanhSachChiTiet() == null) continue;
            for (ChiTietDonHang ct : dh.getDanhSachChiTiet()) {
                if (ct.getSanPhamId() == null) continue;
                if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) courseIds.add(ct.getSanPhamId());
                else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) classIds.add(ct.getSanPhamId());
            }
        }
        java.util.Map<Long, String> courseTitleMap = new java.util.HashMap<>();
        if (!courseIds.isEmpty()) {
            for (Object[] row : khoaHocRepository.findIdAndTieuDeByIdIn(courseIds)) {
                courseTitleMap.put(((Number) row[0]).longValue(), (String) row[1]);
            }
        }
        java.util.Map<Long, String> classTitleMap = new java.util.HashMap<>();
        if (!classIds.isEmpty()) {
            for (Object[] row : lopHocTrucTuyenRepository.findIdAndTieuDeByIdIn(classIds)) {
                classTitleMap.put(((Number) row[0]).longValue(), (String) row[1]);
            }
        }
        for (DonHang dh : danhSachDonHang) {
            if (dh.getDanhSachChiTiet() == null) continue;
            for (ChiTietDonHang ct : dh.getDanhSachChiTiet()) {
                if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                    String title = courseTitleMap.get(ct.getSanPhamId());
                    if (title != null) ct.setTenSanPham(title);
                } else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) {
                    String title = classTitleMap.get(ct.getSanPhamId());
                    if (title != null) ct.setTenSanPham(title);
                }
            }
        }
        model.addAttribute("danhSachDonHang", danhSachDonHang);
        model.addAttribute("danhSachCaHoc1k1", userOpt.map(u -> datLich1k1Service.layDanhSachCaHocCuaHocVien(u.getId())).orElseGet(ArrayList::new));
        return "student/orders";
    }

    @GetMapping({"/yeu-thich", "/wishlist"})
    public String wishlist(Model model, Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        List<DanhSachYeuThich> rawList = userOpt
                .map(u -> danhSachYeuThichRepository.findByNguoiDungId(u.getId()))
                .orElseGet(ArrayList::new);

        java.util.Set<Long> courseIds = new java.util.HashSet<>();
        java.util.Set<Long> tutorIds = new java.util.HashSet<>();
        for (DanhSachYeuThich yt : rawList) {
            if (yt.getMucTieuId() == null || yt.getLoaiYeuThich() == null) continue;
            if (yt.getLoaiYeuThich().name().equals("KHOA_HOC")) courseIds.add(yt.getMucTieuId());
            else if (yt.getLoaiYeuThich().name().equals("GIANG_VIEN")) tutorIds.add(yt.getMucTieuId());
        }

        java.util.Map<Long, KhoaHoc> courseMap = new java.util.HashMap<>();
        if (!courseIds.isEmpty()) {
            for (KhoaHoc kh : khoaHocRepository.findAllWithTutorByIdIn(courseIds)) {
                courseMap.put(kh.getId(), kh);
            }
        }
        java.util.Map<Long, com.studywithme.entity.HoSoGiangVien> tutorMap = new java.util.HashMap<>();
        if (!tutorIds.isEmpty()) {
            for (com.studywithme.entity.HoSoGiangVien gv : hoSoGiangVienRepository.findAllWithUserByIdIn(tutorIds)) {
                tutorMap.put(gv.getId(), gv);
            }
        }

        List<java.util.Map<String, Object>> wishlistItems = new ArrayList<>();
        for (DanhSachYeuThich yt : rawList) {
            boolean isCourse = yt.getLoaiYeuThich() != null && "KHOA_HOC".equals(yt.getLoaiYeuThich().name());
            java.util.Map<String, Object> item = new java.util.HashMap<>();
            item.put("id", yt.getId());
            item.put("isCourse", isCourse);
            item.put("mucTieuId", yt.getMucTieuId());
            item.put("ngayLuu", yt.getNgayLuu());
            if (isCourse) {
                KhoaHoc kh = courseMap.get(yt.getMucTieuId());
                if (kh == null) continue;
                item.put("title", kh.getTieuDe());
                item.put("subtitle", kh.getGiangVien() != null && kh.getGiangVien().getNguoiDung() != null
                        ? kh.getGiangVien().getNguoiDung().getHoTen()
                        : "Khóa học video StudyWithMe");
                item.put("thumb", kh.getAnhDaiDienKhoaHoc());
                item.put("link", "/khoa-hoc/" + kh.getDuongDanSlug());
            } else {
                com.studywithme.entity.HoSoGiangVien gv = tutorMap.get(yt.getMucTieuId());
                if (gv == null) continue;
                item.put("title", gv.getNguoiDung() != null ? gv.getNguoiDung().getHoTen() : "Gia sư StudyWithMe");
                item.put("subtitle", gv.getTieuDeChuyenMon() != null && !gv.getTieuDeChuyenMon().isBlank()
                        ? gv.getTieuDeChuyenMon()
                        : "Gia sư trực tuyến 1-kèm-1");
                item.put("thumb", gv.getNguoiDung() != null ? gv.getNguoiDung().getAnhDaiDien() : null);
                item.put("link", "/gia-su/" + gv.getId());
            }
            wishlistItems.add(item);
        }

        model.addAttribute("danhSachYeuThich", wishlistItems);
        return "student/wishlist";
    }

    @GetMapping("/wishlist/check")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> checkWishlist(
            @RequestParam String loai,
            @RequestParam Long mucTieuId,
            Principal principal) {
        if (principal == null) {
            return org.springframework.http.ResponseEntity.ok(java.util.Map.of("yeuThich", false));
        }
        Optional<NguoiDung> userOpt = nguoiDungRepository.findByEmailIgnoreCase(principal.getName());
        if (userOpt.isEmpty()) {
            return org.springframework.http.ResponseEntity.ok(java.util.Map.of("yeuThich", false));
        }
        com.studywithme.entity.enums.hocvien.LoaiYeuThich loaiEnum;
        try {
            loaiEnum = com.studywithme.entity.enums.hocvien.LoaiYeuThich.valueOf(loai.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return org.springframework.http.ResponseEntity.badRequest()
                    .body(java.util.Map.of("yeuThich", false, "thongBao", "Loại mục yêu thích không hợp lệ."));
        }
        boolean exists = danhSachYeuThichRepository.existsByNguoiDungIdAndLoaiYeuThichAndMucTieuId(
                userOpt.get().getId(), loaiEnum, mucTieuId);
        return org.springframework.http.ResponseEntity.ok(java.util.Map.of("yeuThich", exists));
    }

    @PostMapping("/wishlist/toggle")
    @org.springframework.web.bind.annotation.ResponseBody
    @org.springframework.transaction.annotation.Transactional
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> toggleWishlist(
            @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, Object> body,
            Principal principal) {
        if (principal == null) {
            return org.springframework.http.ResponseEntity.status(401)
                    .body(java.util.Map.of("thanhCong", false, "thongBao", "Vui lòng đăng nhập để lưu yêu thích."));
        }
        NguoiDung user = nguoiDungRepository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null) {
            return org.springframework.http.ResponseEntity.status(401)
                    .body(java.util.Map.of("thanhCong", false, "thongBao", "Không tìm thấy tài khoản."));
        }
        String loaiStr = body != null && body.get("loai") != null ? body.get("loai").toString().trim().toUpperCase() : "";
        Long mucTieuId;
        try {
            mucTieuId = body != null && body.get("mucTieuId") != null ? Long.valueOf(body.get("mucTieuId").toString()) : null;
        } catch (NumberFormatException ex) {
            return org.springframework.http.ResponseEntity.badRequest()
                    .body(java.util.Map.of("thanhCong", false, "thongBao", "Mã mục yêu thích không hợp lệ."));
        }
        if (loaiStr.isEmpty() || mucTieuId == null) {
            return org.springframework.http.ResponseEntity.badRequest()
                    .body(java.util.Map.of("thanhCong", false, "thongBao", "Thiếu thông tin mục yêu thích."));
        }
        com.studywithme.entity.enums.hocvien.LoaiYeuThich loaiEnum;
        try {
            loaiEnum = com.studywithme.entity.enums.hocvien.LoaiYeuThich.valueOf(loaiStr);
        } catch (IllegalArgumentException ex) {
            return org.springframework.http.ResponseEntity.badRequest()
                    .body(java.util.Map.of("thanhCong", false, "thongBao", "Loại mục yêu thích không hợp lệ."));
        }
        boolean exists = danhSachYeuThichRepository.existsByNguoiDungIdAndLoaiYeuThichAndMucTieuId(
                user.getId(), loaiEnum, mucTieuId);
        if (exists) {
            danhSachYeuThichRepository.deleteByNguoiDungIdAndLoaiYeuThichAndMucTieuId(user.getId(), loaiEnum, mucTieuId);
            return org.springframework.http.ResponseEntity.ok(java.util.Map.of(
                    "thanhCong", true, "yeuThich", false, "thongBao", "Đã bỏ khỏi danh sách yêu thích."));
        }
        boolean targetExists = loaiEnum == com.studywithme.entity.enums.hocvien.LoaiYeuThich.KHOA_HOC
                ? khoaHocRepository.existsById(mucTieuId)
                : hoSoGiangVienRepository.existsById(mucTieuId);
        if (!targetExists) {
            return org.springframework.http.ResponseEntity.badRequest()
                    .body(java.util.Map.of("thanhCong", false, "thongBao", "Mục yêu thích không tồn tại."));
        }
        try {
            danhSachYeuThichRepository.save(DanhSachYeuThich.builder()
                    .nguoiDung(user)
                    .loaiYeuThich(loaiEnum)
                    .mucTieuId(mucTieuId)
                    .build());
        } catch (org.springframework.dao.DataIntegrityViolationException ignored) {
            // Chống lỗi 500 khi người dùng bấm đúp nút tim cùng lúc
        }
        return org.springframework.http.ResponseEntity.ok(java.util.Map.of(
                "thanhCong", true, "yeuThich", true, "thongBao", "Đã thêm vào danh sách yêu thích!"));
    }

    @GetMapping({"/ho-so", "/profile"})
    public String profile(Model model, Principal principal) {
        return "student/profile";
    }

    @PostMapping({"/ho-so/cap-nhat", "/profile/cap-nhat"})
    public String capNhatHoSo(@Valid CapNhatHoSoRequest request,
                              BindingResult bindingResult,
                              @RequestParam(value = "avatarFile", required = false) MultipartFile avatarFile,
                              Principal principal,
                              RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        if (bindingResult.hasErrors()) {
            String err = bindingResult.getAllErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute("errorMessage", err != null ? err : "Thông tin hồ sơ không hợp lệ.");
            return "redirect:/student/profile";
        }
        try {
            if (avatarFile != null && !avatarFile.isEmpty()) {
                request.setAnhDaiDien(fileStorageService.luuAnh(avatarFile, FileStorageService.FOLDER_AVATARS));
            }
            profileService.capNhatThongTin(principal.getName(), request);
            redirectAttributes.addFlashAttribute("message", "Cập nhật thông tin học viên thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không thể cập nhật hồ sơ: " + e.getMessage());
        }
        return "redirect:/student/profile";
    }

    @PostMapping({"/ho-so/doi-mat-khau", "/profile/doi-mat-khau"})
    public String doiMatKhau(@Valid DoiMatKhauRequest request, BindingResult bindingResult, Principal principal,
                             HttpServletRequest httpRequest, jakarta.servlet.http.HttpServletResponse httpResponse,
                             RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        if (bindingResult.hasErrors()) {
            String err = bindingResult.getAllErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute("passwordErrorMessage", err != null ? err : "Thông tin mật khẩu không hợp lệ.");
            return "redirect:/student/profile";
        }
        try {
            profileService.doiMatKhau(principal.getName(), request);
            NguoiDung updated = profileService.layThongTinNguoiDung(principal.getName());
            String freshToken = jwtTokenProvider.generateTokenFromUserPrincipal(com.studywithme.security.UserPrincipal.create(updated));
            httpResponse.addHeader(org.springframework.http.HttpHeaders.SET_COOKIE,
                    jwtTokenProvider.buildAuthCookie(freshToken, httpRequest.isSecure()).toString());
            redirectAttributes.addFlashAttribute("passwordSuccessMessage", "Đổi mật khẩu thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("passwordErrorMessage", e.getMessage());
        }
        return "redirect:/student/profile";
    }

    /**
     * Trang S3: Phòng học video trực tuyến & Trình phát LMS Player
     */
    @GetMapping({"/learn/{slug}", "/hoc-tap/{slug}"})
    public String learn(@PathVariable("slug") String slug,
                        @RequestParam(value = "lessonId", required = false) Long lessonId,
                        Model model,
                        Principal principal) {
        Optional<NguoiDung> userOpt = resolveCurrentUser(model, principal);
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }
        try {
            PhongHocDto phongHoc = studentLearningService.layThongTinPhongHoc(slug, userOpt.get().getId(), lessonId);
            model.addAttribute("title", phongHoc.getKhoaHoc().getTieuDe() + " - Phòng Học Trực Tuyến");
            model.addAttribute("phongHoc", phongHoc);
            model.addAttribute("khoaHoc", phongHoc.getKhoaHoc());
            model.addAttribute("danhSachChuongHoc", phongHoc.getDanhSachChuongHoc());
            model.addAttribute("baiHocHienTai", phongHoc.getBaiHocHienTai());
            model.addAttribute("baiHocTruoc", phongHoc.getBaiHocTruoc());
            model.addAttribute("baiHocTiepTheo", phongHoc.getBaiHocTiepTheo());
            model.addAttribute("tapHopBaiHocDaHoanThanh", phongHoc.getTapHopBaiHocDaHoanThanh());
            model.addAttribute("phanTramTienDo", phongHoc.getPhanTramTienDo());
            model.addAttribute("soBaiDaHoanThanh", phongHoc.getSoBaiDaHoanThanh());
            model.addAttribute("tongSoBaiHoc", phongHoc.getTongSoBaiHoc());
            model.addAttribute("embedVideoUrl", phongHoc.getEmbedVideoUrl());
            return "student/learning";
        } catch (AccessDeniedException e) {
            return "redirect:/khoa-hoc/" + slug + "?chuaGhiDanh=true";
        } catch (Exception e) {
            return "redirect:/student/courses?error=notfound";
        }
    }
}
