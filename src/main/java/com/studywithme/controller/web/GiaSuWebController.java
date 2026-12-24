package com.studywithme.controller.web;

import com.studywithme.dto.tutor.LichDaySlotDto;
import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.DatLich1k1Repository;
import com.studywithme.service.GiaSuService;
import com.studywithme.service.LichDayGiaSuService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/gia-su")
public class GiaSuWebController {

    private static final Locale LOCALE_VN = Locale.of("vi", "VN");

    private final GiaSuService giaSuService;
    private final LichDayGiaSuService lichDayGiaSuService;
    private final DatLich1k1Repository datLich1k1Repository;
    private final DangKyLopHocRepository dangKyLopHocRepository;

    public GiaSuWebController(GiaSuService giaSuService,
                              LichDayGiaSuService lichDayGiaSuService,
                              DatLich1k1Repository datLich1k1Repository,
                              DangKyLopHocRepository dangKyLopHocRepository) {
        this.giaSuService = giaSuService;
        this.lichDayGiaSuService = lichDayGiaSuService;
        this.datLich1k1Repository = datLich1k1Repository;
        this.dangKyLopHocRepository = dangKyLopHocRepository;
    }

    /**
     * Trang H4: Danh sách & Khám phá Gia sư (Tutor Directory)
     */
    @GetMapping({"", "/"})
    public String index(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String grade,
            @RequestParam(required = false) String chungChi,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "moi-nhat") String sort,
            Model model) {

        String effectiveKeyword = (keyword != null && !keyword.isBlank()) ? keyword : grade;
        Sort sortObj = "cu-nhat".equals(sort)
                ? Sort.by(Sort.Direction.ASC, "ngayTao")
                : ("ten-az".equals(sort) ? Sort.by(Sort.Direction.ASC, "nguoiDung.hoTen") : Sort.by(Sort.Direction.DESC, "ngayTao"));
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, sortObj);

        Page<HoSoGiangVien> tutors = giaSuService.locGiaSu(effectiveKeyword, chungChi, pageable);

        java.util.Map<Long, String> tutorRatings = new java.util.HashMap<>();
        for (HoSoGiangVien t : tutors.getContent()) {
            List<DatLich1k1> rated = datLich1k1Repository.findByGiangVienIdOrderByThoiGianBatDauDesc(t.getId()).stream()
                    .filter(b -> b.getDanhGiaSao() != null && b.getDanhGiaSao() > 0)
                    .toList();
            if (!rated.isEmpty()) {
                double avg = rated.stream().mapToInt(DatLich1k1::getDanhGiaSao).average().orElse(0.0);
                tutorRatings.put(t.getId(), String.format(Locale.US, "%.1f", avg));
            }
        }

        model.addAttribute("tutors", tutors);
        model.addAttribute("tutorRatings", tutorRatings);
        model.addAttribute("totalTutors", tutors.getTotalElements());
        model.addAttribute("selectedKeyword", effectiveKeyword != null ? effectiveKeyword : "");
        model.addAttribute("selectedChungChi", chungChi != null ? chungChi : "");
        model.addAttribute("selectedSort", sort);
        model.addAttribute("currentPage", safePage);
        model.addAttribute("totalPages", tutors.getTotalPages());
        model.addAttribute("activePage", "tutors");

        return "tutors/index";
    }

    /**
     * Trang H5: Chi tiết Hồ sơ Gia sư (Tutor Public Profile)
     */
    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        HoSoGiangVien tutor = giaSuService.layChiTietGiaSu(id);
        List<LopHocTrucTuyen> onlineClasses = giaSuService.layLopHocCuaGiaSu(id);
        List<KhoaHoc> courses = giaSuService.layKhoaHocCuaGiaSu(id);
        List<HoSoGiangVien> similarTutors = giaSuService.layGiaSuTuongTu(id);
        List<LichDaySlotDto> lichDaySlots = lichDayGiaSuService.layDanhSachLichDayKhaDung(id);

        List<DatLich1k1> allBookings = datLich1k1Repository.findByGiangVienIdOrderByThoiGianBatDauDesc(id);
        List<DatLich1k1> tutorReviews = allBookings.stream()
                .filter(b -> b.getDanhGiaSao() != null && b.getDanhGiaSao() > 0)
                .toList();
        int reviewCount = tutorReviews.size();
        String avgRatingText = reviewCount > 0
                ? String.format(Locale.US, "%.1f",
                        tutorReviews.stream().mapToInt(DatLich1k1::getDanhGiaSao).average().orElse(0.0))
                : null;

        long courseStudents = courses.stream()
                .mapToLong(k -> k.getTongSoHocVien() != null ? k.getTongSoHocVien() : 0L)
                .sum();
        long classStudents = dangKyLopHocRepository.countByLopHocGiangVienId(id);
        long oneOnOneStudents = allBookings.stream()
                .filter(b -> b.getTrangThai() == TrangThaiDatLich.DA_THANH_TOAN_KY_QUY
                        || b.getTrangThai() == TrangThaiDatLich.DANG_DIEN_RA
                        || b.getTrangThai() == TrangThaiDatLich.HOAN_THANH)
                .map(b -> b.getHocVien() != null ? b.getHocVien().getId() : null)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .count();
        long totalStudents = courseStudents + classStudents + oneOnOneStudents;

        BigDecimal minFee = lichDaySlots.stream()
                .map(LichDaySlotDto::getHocPhiMoiGio)
                .filter(p -> p != null && p.compareTo(BigDecimal.ZERO) > 0)
                .min(BigDecimal::compareTo)
                .orElseGet(() -> onlineClasses.stream()
                        .map(LopHocTrucTuyen::getHocPhiMoiHocVien)
                        .filter(p -> p != null && p.compareTo(BigDecimal.ZERO) > 0)
                        .min(BigDecimal::compareTo)
                        .orElse(null));
        String minHourlyFeeFormat = minFee != null ? NumberFormat.getInstance(LOCALE_VN).format(minFee) + " đ" : null;

        model.addAttribute("tutor", tutor);
        model.addAttribute("onlineClasses", onlineClasses);
        model.addAttribute("courses", courses);
        model.addAttribute("similarTutors", similarTutors);
        model.addAttribute("lichDaySlots", lichDaySlots);
        model.addAttribute("tutorReviews", tutorReviews);
        model.addAttribute("reviewCount", reviewCount);
        model.addAttribute("avgRatingText", avgRatingText);
        model.addAttribute("totalStudents", totalStudents);
        model.addAttribute("minHourlyFeeFormat", minHourlyFeeFormat);
        model.addAttribute("activePage", "tutors");

        return "tutors/detail";
    }
}
