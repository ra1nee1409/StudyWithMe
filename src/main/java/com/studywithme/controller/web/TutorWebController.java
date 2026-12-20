package com.studywithme.controller.web;

import com.studywithme.dto.tutor.DatLich1k1Dto;
import com.studywithme.dto.tutor.LichDaySlotDto;
import com.studywithme.dto.user.CapNhatHoSoRequest;
import com.studywithme.dto.user.DoiMatKhauRequest;
import com.studywithme.entity.ChungChiGiangVien;
import com.studywithme.entity.DangKyLopHoc;
import com.studywithme.entity.DanhMuc;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.LichSuViTien;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.YeuCauRutTien;
import com.studywithme.entity.enums.admin.LoaiGiaoDichVi;
import com.studywithme.entity.enums.admin.TrangThaiKhoaHoc;
import com.studywithme.entity.enums.admin.TrangThaiRutTien;
import com.studywithme.entity.enums.giaovien.LoaiLichDay;
import com.studywithme.entity.enums.giaovien.ThuTrongTuan;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.repository.ChungChiGiangVienRepository;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.DanhMucRepository;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.LichSuViTienRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.repository.YeuCauRutTienRepository;
import com.studywithme.service.DatLich1k1Service;
import com.studywithme.service.FileStorageService;
import com.studywithme.service.LichDayGiaSuService;
import com.studywithme.service.PaymentService;
import com.studywithme.service.ProfileService;
import com.studywithme.service.TutorKhoaHocService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Controller
@RequestMapping("/tutor")
@PreAuthorize("hasAuthority('ROLE_GIANG_VIEN')")
@RequiredArgsConstructor
public class TutorWebController {

    private final NguoiDungRepository nguoiDungRepository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final DangKyLopHocRepository dangKyLopHocRepository;
    private final LichSuViTienRepository lichSuViTienRepository;
    private final ChungChiGiangVienRepository chungChiGiangVienRepository;
    private final ProfileService profileService;
    private final FileStorageService fileStorageService;
    private final TutorKhoaHocService tutorKhoaHocService;
    private final DanhMucRepository danhMucRepository;
    private final LichDayGiaSuService lichDayGiaSuService;
    private final DatLich1k1Service datLich1k1Service;
    private final DatLich1k1Repository datLich1k1Repository;
    private final YeuCauRutTienRepository yeuCauRutTienRepository;
    private final PaymentService paymentService;
    private final com.studywithme.security.JwtTokenProvider jwtTokenProvider;

    private static final Locale LOCALE_VN = Locale.of("vi", "VN");

    // Tái sử dụng hoSoGiangVien đã nạp ở loadTutorCommonData để tránh lặp 2 truy vấn DB trên mỗi trang
    private Optional<HoSoGiangVien> resolveHoSo(Model model, Principal principal) {
        Object attr = model.getAttribute("hoSoGiangVien");
        if (attr instanceof HoSoGiangVien hs) {
            return Optional.of(hs);
        }
        if (principal == null) return Optional.empty();
        return nguoiDungRepository.findByEmail(principal.getName())
                .flatMap(user -> hoSoGiangVienRepository.findByNguoiDungId(user.getId()));
    }

    @ModelAttribute
    public void loadTutorCommonData(Model model, Principal principal, HttpServletRequest request) {
        // Bỏ qua các truy vấn sidebar trên POST (chỉ redirect)
        if (request != null && !"GET".equalsIgnoreCase(request.getMethod())) {
            return;
        }
        String tutorName = "Giảng viên";
        long tongLopHoc = 0;
        long tongHocVien = 0;
        BigDecimal soDuVi = BigDecimal.ZERO;
        NguoiDung currentUser = null;
        HoSoGiangVien hoSo = null;

        if (principal != null) {
            currentUser = nguoiDungRepository.findByEmail(principal.getName()).orElse(null);
            if (currentUser != null) {
                tutorName = (currentUser.getHoTen() != null && !currentUser.getHoTen().isBlank())
                        ? currentUser.getHoTen() : currentUser.getEmail();
                hoSo = hoSoGiangVienRepository.findByNguoiDungId(currentUser.getId()).orElse(null);
                if (hoSo != null) {
                    long active1k1Count = datLich1k1Repository.countByGiangVienIdAndTrangThaiIn(
                            hoSo.getId(),
                            List.of(TrangThaiDatLich.CHO_XAC_NHAN, TrangThaiDatLich.CHO_THANH_TOAN,
                                    TrangThaiDatLich.DA_THANH_TOAN_KY_QUY, TrangThaiDatLich.DANG_DIEN_RA));
                    tongLopHoc = lopHocTrucTuyenRepository.countByGiangVienId(hoSo.getId()) + active1k1Count;
                    tongHocVien = dangKyLopHocRepository.countByLopHocGiangVienId(hoSo.getId()) + active1k1Count;
                    if (hoSo.getSoDuVi() != null) {
                        soDuVi = hoSo.getSoDuVi();
                    }
                }
            }
        }

        model.addAttribute("tutorName", tutorName);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("tongLopHoc", tongLopHoc);
        model.addAttribute("tongHocVien", tongHocVien);
        model.addAttribute("soDuViFormat", NumberFormat.getInstance(LOCALE_VN).format(soDuVi));
        model.addAttribute("hoSoGiangVien", hoSo);
    }

    @GetMapping({"", "/", "/dashboard"})
    public String dashboard(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        hoSoOpt.ifPresent(hs -> paymentService.dongBoCaHoc1k1ChoThanhToanGiaSu(hs.getId()));
        model.addAttribute("danhSachLop", hoSoOpt.map(hs -> lopHocTrucTuyenRepository.findByGiangVienIdOrderByNgayTaoDesc(hs.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachHocVien", hoSoOpt.map(hs -> dangKyLopHocRepository.findByLopHocGiangVienId(hs.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachCaHoc1k1", hoSoOpt.map(hs -> datLich1k1Service.layDanhSachCaHocCuaGiaSu(hs.getId(), null)).orElseGet(ArrayList::new));
        return "tutor/dashboard";
    }

    @GetMapping({"/lop-hoc", "/classes"})
    public String classes(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        model.addAttribute("danhSachLop", hoSoOpt.map(hs -> lopHocTrucTuyenRepository.findByGiangVienIdOrderByNgayTaoDesc(hs.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachDanhMuc", danhMucRepository.findAllByOrderByThuTuHienThiAsc());
        return "tutor/classes";
    }

    @GetMapping({"/khoa-hoc", "/courses"})
    public String courses(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        List<KhoaHoc> danhSachKhoaHoc = hoSoOpt
                .map(hs -> tutorKhoaHocService.layDanhSachKhoaHocCuaGiangVien(hs.getId()))
                .orElseGet(ArrayList::new);

        long daXuatBan = 0, choDuyet = 0, biTuChoi = 0;
        for (KhoaHoc k : danhSachKhoaHoc) {
            if (k.getTrangThai() == TrangThaiKhoaHoc.DA_XUAT_BAN) daXuatBan++;
            else if (k.getTrangThai() == TrangThaiKhoaHoc.CHO_DUYET) choDuyet++;
            else if (k.getTrangThai() == TrangThaiKhoaHoc.TU_CHOI) biTuChoi++;
        }

        model.addAttribute("danhSachKhoaHoc", danhSachKhoaHoc);
        model.addAttribute("danhSachDanhMuc", danhMucRepository.findAllByOrderByThuTuHienThiAsc());
        model.addAttribute("kpiTongKhoaHoc", (long) danhSachKhoaHoc.size());
        model.addAttribute("kpiDaXuatBan", daXuatBan);
        model.addAttribute("kpiChoDuyet", choDuyet);
        model.addAttribute("kpiBiTuChoi", biTuChoi);
        return "tutor/courses";
    }

    @GetMapping({"/lich-day", "/schedule"})
    public String schedule(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        List<LopHocTrucTuyen> danhSachLop = hoSoOpt
                .map(hs -> lopHocTrucTuyenRepository.findByGiangVienIdOrderByNgayTaoDesc(hs.getId()))
                .orElseGet(ArrayList::new);
        List<LichDaySlotDto> danhSachLichDay = hoSoOpt
                .map(hs -> lichDayGiaSuService.layDanhSachLichDay(hs.getId()))
                .orElseGet(ArrayList::new);

        java.util.Map<ThuTrongTuan, List<LichDaySlotDto>> slotsTheoThu = new java.util.EnumMap<>(ThuTrongTuan.class);
        for (ThuTrongTuan thu : ThuTrongTuan.values()) {
            slotsTheoThu.put(thu, new ArrayList<>());
        }
        for (LichDaySlotDto slot : danhSachLichDay) {
            if (slot.getThuTrongTuan() != null) {
                slotsTheoThu.get(slot.getThuTrongTuan()).add(slot);
            }
        }

        model.addAttribute("danhSachLop", danhSachLop);
        model.addAttribute("danhSachLichDay", danhSachLichDay);
        model.addAttribute("slotsTheoThu", slotsTheoThu);
        model.addAttribute("cacThuTrongTuan", ThuTrongTuan.values());
        model.addAttribute("cacLoaiLich", LoaiLichDay.values());
        return "tutor/schedule";
    }

    @GetMapping({"/ca-hoc", "/sessions"})
    public String caHoc(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        hoSoOpt.ifPresent(hs -> paymentService.dongBoCaHoc1k1ChoThanhToanGiaSu(hs.getId()));
        List<DatLich1k1Dto> danhSachCaHoc = hoSoOpt
                .map(hs -> datLich1k1Service.layDanhSachCaHocCuaGiaSu(hs.getId(), null))
                .orElseGet(ArrayList::new);

        long soCaChoXacNhan = 0, soCaSapDienRa = 0, soCaHoanThanh = 0;
        for (DatLich1k1Dto c : danhSachCaHoc) {
            if (c.getTrangThai() == TrangThaiDatLich.CHO_XAC_NHAN) soCaChoXacNhan++;
            else if (c.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY || c.getTrangThai() == TrangThaiDatLich.DANG_DIEN_RA) soCaSapDienRa++;
            else if (c.getTrangThai() == TrangThaiDatLich.HOAN_THANH) soCaHoanThanh++;
        }

        model.addAttribute("danhSachCaHoc", danhSachCaHoc);
        model.addAttribute("soCaChoXacNhan", soCaChoXacNhan);
        model.addAttribute("soCaSapDienRa", soCaSapDienRa);
        model.addAttribute("soCaHoanThanh", soCaHoanThanh);
        return "tutor/ca-hoc";
    }

    @GetMapping({"/hoc-vien", "/students"})
    public String students(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        hoSoOpt.ifPresent(hs -> paymentService.dongBoCaHoc1k1ChoThanhToanGiaSu(hs.getId()));
        model.addAttribute("danhSachHocVien", hoSoOpt.map(hs -> dangKyLopHocRepository.findByLopHocGiangVienId(hs.getId())).orElseGet(ArrayList::new));
        model.addAttribute("danhSachCaHoc1k1", hoSoOpt.map(hs -> datLich1k1Service.layDanhSachCaHocCuaGiaSu(hs.getId(), null)).orElseGet(ArrayList::new));
        return "tutor/students";
    }

    @GetMapping({"/vi-tien", "/wallet"})
    public String wallet(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        List<LichSuViTien> danhSachGiaoDich = hoSoOpt
                .map(hs -> lichSuViTienRepository.findByGiangVienIdOrderByNgayTaoDesc(hs.getId()))
                .orElseGet(ArrayList::new);

        BigDecimal tongThuNhap = danhSachGiaoDich.stream()
                .filter(gd -> gd.getLoaiGiaoDich() == LoaiGiaoDichVi.TIEN_BAN_KHOA_HOC
                        || gd.getLoaiGiaoDich() == LoaiGiaoDichVi.TIEN_BAN_LOP_HOC
                        || gd.getLoaiGiaoDich() == LoaiGiaoDichVi.TIEN_DAY_KEM_1K1)
                .map(LichSuViTien::getSoTienBienDong)
                .filter(tien -> tien != null && tien.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal tongDangChoRut = hoSoOpt
                .map(hs -> yeuCauRutTienRepository.sumSoTienByGiangVienIdAndTrangThai(hs.getId(), TrangThaiRutTien.CHO_XU_LY))
                .orElse(BigDecimal.ZERO);
        List<YeuCauRutTien> danhSachYeuCauRut = hoSoOpt
                .map(hs -> yeuCauRutTienRepository.findByGiangVienIdOrderByNgayTaoDesc(hs.getId()))
                .orElseGet(ArrayList::new);

        model.addAttribute("danhSachGiaoDich", danhSachGiaoDich);
        model.addAttribute("danhSachYeuCauRut", danhSachYeuCauRut);
        model.addAttribute("tongThuNhapFormat", NumberFormat.getInstance(LOCALE_VN).format(tongThuNhap));
        model.addAttribute("tongDangChoRutFormat", NumberFormat.getInstance(LOCALE_VN).format(tongDangChoRut != null ? tongDangChoRut : BigDecimal.ZERO));
        return "tutor/wallet";
    }

    @GetMapping({"/ho-so", "/profile"})
    public String profile(Model model, Principal principal) {
        Optional<HoSoGiangVien> hoSoOpt = resolveHoSo(model, principal);
        model.addAttribute("danhSachChungChi", hoSoOpt.map(hs -> chungChiGiangVienRepository.findByGiangVienId(hs.getId())).orElseGet(ArrayList::new));
        return "tutor/profile";
    }

    @PostMapping({"/ho-so/cap-nhat", "/profile/cap-nhat"})
    public String capNhatHoSo(CapNhatHoSoRequest request,
                              @RequestParam(value = "avatarFile", required = false) MultipartFile avatarFile,
                              Principal principal,
                              RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        try {
            if (avatarFile != null && !avatarFile.isEmpty()) {
                request.setAnhDaiDien(fileStorageService.luuAnh(avatarFile, FileStorageService.FOLDER_AVATARS));
            }
            profileService.capNhatThongTin(principal.getName(), request);
            redirectAttributes.addFlashAttribute("message", "Cập nhật hồ sơ giảng viên thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không thể cập nhật hồ sơ: " + e.getMessage());
        }
        return "redirect:/tutor/profile";
    }

    @PostMapping({"/ho-so/doi-mat-khau", "/profile/doi-mat-khau"})
    public String doiMatKhau(@jakarta.validation.Valid DoiMatKhauRequest request,
                             org.springframework.validation.BindingResult bindingResult,
                             Principal principal,
                             HttpServletRequest httpRequest, jakarta.servlet.http.HttpServletResponse httpResponse,
                             RedirectAttributes redirectAttributes) {
        if (principal == null) return "redirect:/login";
        if (bindingResult.hasErrors()) {
            String err = bindingResult.getAllErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute("passwordErrorMessage", err != null ? err : "Thông tin mật khẩu không hợp lệ.");
            return "redirect:/tutor/profile";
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
        return "redirect:/tutor/profile";
    }
}
