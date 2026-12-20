package com.studywithme.controller.api;

import com.studywithme.dto.request.TienDoBaiHocRequest;
import com.studywithme.dto.response.ApiResponse;
import com.studywithme.dto.response.PhongHocDto;
import com.studywithme.dto.response.TienDoKhoaHocResponse;
import com.studywithme.entity.DangKyLopHoc;
import com.studywithme.entity.DonHang;
import com.studywithme.entity.GhiDanhKhoaHoc;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import com.studywithme.repository.DangKyLopHocRepository;
import com.studywithme.repository.DonHangRepository;
import com.studywithme.repository.GhiDanhKhoaHocRepository;
import com.studywithme.repository.KhoaHocRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.security.UserPrincipal;
import com.studywithme.service.PaymentService;
import com.studywithme.service.StudentLearningService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping
@PreAuthorize("isAuthenticated()")
public class StudentApiController {

    private final StudentLearningService studentLearningService;
    private final NguoiDungRepository nguoiDungRepository;
    private final GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository;
    private final DangKyLopHocRepository dangKyLopHocRepository;
    private final DonHangRepository donHangRepository;
    private final KhoaHocRepository khoaHocRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final PaymentService paymentService;

    public StudentApiController(StudentLearningService studentLearningService,
                                NguoiDungRepository nguoiDungRepository,
                                GhiDanhKhoaHocRepository ghiDanhKhoaHocRepository,
                                DangKyLopHocRepository dangKyLopHocRepository,
                                DonHangRepository donHangRepository,
                                KhoaHocRepository khoaHocRepository,
                                LopHocTrucTuyenRepository lopHocTrucTuyenRepository,
                                PaymentService paymentService) {
        this.studentLearningService = studentLearningService;
        this.nguoiDungRepository = nguoiDungRepository;
        this.ghiDanhKhoaHocRepository = ghiDanhKhoaHocRepository;
        this.dangKyLopHocRepository = dangKyLopHocRepository;
        this.donHangRepository = donHangRepository;
        this.khoaHocRepository = khoaHocRepository;
        this.lopHocTrucTuyenRepository = lopHocTrucTuyenRepository;
        this.paymentService = paymentService;
    }

    private Long resolveUserId(UserPrincipal userPrincipal, Principal principal) {
        if (userPrincipal != null && userPrincipal.getId() != null) {
            return userPrincipal.getId();
        }
        if (principal != null) {
            return nguoiDungRepository.findByEmail(principal.getName())
                    .map(NguoiDung::getId)
                    .orElseThrow(() -> new IllegalArgumentException("Không xác định được người dùng"));
        }
        throw new IllegalArgumentException("Người dùng chưa được xác thực");
    }

    /**
     * Danh sách khóa học đã ghi danh của học viên
     */
    @GetMapping("/api/hoc-vien/khoa-hoc")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> layKhoaHocCuaToi(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            Principal principal) {
        Long userId = resolveUserId(userPrincipal, principal);
        paymentService.dongBoDonHangChoThanhToan(userId);
        List<GhiDanhKhoaHoc> list = ghiDanhKhoaHocRepository.findByNguoiDungIdOrderByNgayGhiDanhDesc(userId);
        List<Map<String, Object>> data = list.stream().map(gd -> {
            KhoaHoc kh = gd.getKhoaHoc();
            Map<String, Object> item = new HashMap<>();
            item.put("id", gd.getId());
            item.put("khoaHocId", kh != null ? kh.getId() : null);
            item.put("tieuDe", kh != null ? kh.getTieuDe() : null);
            item.put("duongDanSlug", kh != null ? kh.getDuongDanSlug() : null);
            item.put("anhDaiDien", kh != null ? kh.getAnhDaiDienKhoaHoc() : null);
            item.put("tenDanhMuc", kh != null && kh.getDanhMuc() != null ? kh.getDanhMuc().getTenDanhMuc() : null);
            item.put("tenGiangVien", kh != null && kh.getGiangVien() != null && kh.getGiangVien().getNguoiDung() != null
                    ? kh.getGiangVien().getNguoiDung().getHoTen() : null);
            item.put("phanTramTienDo", gd.getPhanTramTienDo());
            item.put("ngayGhiDanh", gd.getNgayGhiDanh());
            return item;
        }).toList();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách khóa học đã ghi danh thành công", data));
    }

    /**
     * Danh sách lớp học trực tuyến đã đăng ký của học viên
     */
    @GetMapping("/api/hoc-vien/lop-hoc")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> layLopHocCuaToi(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            Principal principal) {
        Long userId = resolveUserId(userPrincipal, principal);
        paymentService.dongBoDonHangChoThanhToan(userId);
        List<DangKyLopHoc> list = dangKyLopHocRepository.findByHocVienId(userId);
        List<Map<String, Object>> data = list.stream().map(dk -> {
            LopHocTrucTuyen lh = dk.getLopHoc();
            Map<String, Object> item = new HashMap<>();
            item.put("id", dk.getId());
            item.put("lopHocId", lh != null ? lh.getId() : null);
            item.put("tieuDeLop", lh != null ? lh.getTieuDeLop() : null);
            item.put("lichHocTrongTuan", lh != null ? lh.getLichHocTrongTuan() : null);
            item.put("ngayBatDau", lh != null ? lh.getNgayBatDau() : null);
            item.put("ngayKetThuc", lh != null ? lh.getNgayKetThuc() : null);
            item.put("linkPhongHoc", lh != null ? lh.getLinkPhongHoc() : null);
            item.put("tenDanhMuc", lh != null && lh.getDanhMuc() != null ? lh.getDanhMuc().getTenDanhMuc() : null);
            item.put("tenGiangVien", lh != null && lh.getGiangVien() != null && lh.getGiangVien().getNguoiDung() != null
                    ? lh.getGiangVien().getNguoiDung().getHoTen() : null);
            item.put("trangThaiThamGia", dk.getTrangThaiThamGia() != null ? dk.getTrangThaiThamGia().name() : null);
            item.put("ngayDangKy", dk.getNgayDangKy());
            return item;
        }).toList();
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách lớp học trực tuyến thành công", data));
    }

    /**
     * Lấy dữ liệu phòng học video LMS (chương, bài học, video embed, tiến độ)
     */
    @GetMapping("/api/hoc-vien/hoc-tap/{slug}")
    public ResponseEntity<ApiResponse<PhongHocDto>> layThongTinPhongHoc(
            @PathVariable String slug,
            @RequestParam(required = false) Long lessonId,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            Principal principal) {
        Long userId = resolveUserId(userPrincipal, principal);
        PhongHocDto phongHoc = studentLearningService.layThongTinPhongHoc(slug, userId, lessonId);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin phòng học thành công", phongHoc));
    }

    /**
     * Lịch sử đơn hàng của học viên
     */
    @GetMapping("/api/hoc-vien/don-hang")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> layLichSuDonHang(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            Principal principal) {
        Long userId = resolveUserId(userPrincipal, principal);
        paymentService.dongBoDonHangChoThanhToan(userId);
        List<DonHang> orders = donHangRepository.findByNguoiDungIdOrderByNgayTaoDonDesc(userId);
        java.util.Set<Long> courseIds = new java.util.HashSet<>();
        java.util.Set<Long> classIds = new java.util.HashSet<>();
        for (DonHang dh : orders) {
            if (dh.getDanhSachChiTiet() == null) continue;
            for (var ct : dh.getDanhSachChiTiet()) {
                if (ct.getSanPhamId() == null) continue;
                if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) courseIds.add(ct.getSanPhamId());
                else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) classIds.add(ct.getSanPhamId());
            }
        }
        Map<Long, String> courseTitleMap = new HashMap<>();
        if (!courseIds.isEmpty()) {
            for (Object[] row : khoaHocRepository.findIdAndTieuDeByIdIn(courseIds)) {
                courseTitleMap.put(((Number) row[0]).longValue(), (String) row[1]);
            }
        }
        Map<Long, String> classTitleMap = new HashMap<>();
        if (!classIds.isEmpty()) {
            for (Object[] row : lopHocTrucTuyenRepository.findIdAndTieuDeByIdIn(classIds)) {
                classTitleMap.put(((Number) row[0]).longValue(), (String) row[1]);
            }
        }
        List<Map<String, Object>> data = orders.stream().map(dh -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", dh.getId());
            item.put("maDonHang", dh.getMaDonHang());
            item.put("tongTienThanhToan", dh.getTongTienThanhToan());
            item.put("phuongThucThanhToan", dh.getPhuongThucThanhToan());
            item.put("trangThaiThanhToan", dh.getTrangThaiThanhToan());
            item.put("ngayTaoDon", dh.getNgayTaoDon());
            item.put("ngayThanhToan", dh.getNgayThanhToan());
            item.put("orderCodePayos", dh.getOrderCodePayos());
            item.put("chiTiet", dh.getDanhSachChiTiet().stream().map(ct -> {
                String tenSp = ct.getTenSanPham();
                if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                    tenSp = courseTitleMap.getOrDefault(ct.getSanPhamId(), tenSp);
                } else if (ct.getLoaiSanPham() == LoaiSanPhamDonHang.LOP_HOC_GIA_SU) {
                    tenSp = classTitleMap.getOrDefault(ct.getSanPhamId(), tenSp);
                }
                Map<String, Object> ctMap = new HashMap<>();
                ctMap.put("id", ct.getId());
                ctMap.put("loaiSanPham", ct.getLoaiSanPham());
                ctMap.put("sanPhamId", ct.getSanPhamId());
                ctMap.put("tenSanPham", tenSp);
                ctMap.put("donGia", ct.getDonGia());
                return ctMap;
            }).toList());
            return item;
        }).toList();
        return ResponseEntity.ok(ApiResponse.success("Lấy lịch sử đơn hàng thành công", data));
    }

    /**
     * Cập nhật trạng thái hoàn thành bài học (LMS Learning Player)
     */
    @PostMapping({"/api/hoc-vien/tien-do", "/api/student/learning/toggle-complete"})
    public ResponseEntity<ApiResponse<TienDoKhoaHocResponse>> capNhatTienDo(
            @Valid @RequestBody TienDoBaiHocRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            Principal principal) {

        Long userId = resolveUserId(userPrincipal, principal);
        TienDoKhoaHocResponse response = studentLearningService.capNhatTienDo(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật tiến độ học tập thành công", response));
    }
}

