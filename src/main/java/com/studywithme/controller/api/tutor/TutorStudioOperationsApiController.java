package com.studywithme.controller.api.tutor;

import com.studywithme.dto.response.ApiResponse;
import com.studywithme.dto.response.YeuCauRutTienResponse;
import com.studywithme.entity.DanhMuc;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.YeuCauRutTien;
import com.studywithme.entity.enums.admin.TrangThaiRutTien;
import com.studywithme.entity.enums.giaovien.TrangThaiLopHoc;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.DanhMucRepository;
import com.studywithme.repository.HoSoGiangVienRepository;
import com.studywithme.repository.LopHocTrucTuyenRepository;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.repository.YeuCauRutTienRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import java.util.Map;

/**
 * Các thao tác thật của Giảng viên: gửi lệnh rút tiền về ngân hàng và mở lớp học trực tuyến mới.
 */
@RestController
@RequestMapping({"/api/giang-vien", "/api/tutor"})
@PreAuthorize("hasAuthority('ROLE_GIANG_VIEN')")
@RequiredArgsConstructor
public class TutorStudioOperationsApiController {

    private static final BigDecimal MIN_WITHDRAW_VND = BigDecimal.valueOf(10_000);

    private final NguoiDungRepository nguoiDungRepository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final YeuCauRutTienRepository yeuCauRutTienRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final DanhMucRepository danhMucRepository;

    private HoSoGiangVien getLockedTutor(Principal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Vui lòng đăng nhập.");
        }
        NguoiDung user = nguoiDungRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng."));
        HoSoGiangVien hoSo = hoSoGiangVienRepository.findByNguoiDungId(user.getId())
                .orElseThrow(() -> new AccessDeniedException("Tài khoản chưa có hồ sơ giảng viên."));
        return hoSoGiangVienRepository.findByIdForUpdate(hoSo.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ giảng viên."));
    }

    @PostMapping("/vi-tien/rut-tien")
    @Transactional
    public ResponseEntity<ApiResponse<YeuCauRutTienResponse>> taoYeuCauRutTien(
            @RequestBody Map<String, Object> body,
            Principal principal) {
        if (body == null) {
            throw new IllegalArgumentException("Dữ liệu yêu cầu rút tiền không được để trống.");
        }
        String tenNganHang = readString(body.get("tenNganHang"));
        String soTaiKhoan = readString(body.get("soTaiKhoan"));
        String tenChuTaiKhoan = readString(body.get("tenChuTaiKhoan"));
        BigDecimal soTienRut = readMoney(body.get("soTienRut"));

        if (tenNganHang.isEmpty() || soTaiKhoan.isEmpty() || tenChuTaiKhoan.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ ngân hàng, số tài khoản và tên chủ tài khoản.");
        }
        if (!soTaiKhoan.matches("^[0-9]{6,25}$")) {
            throw new IllegalArgumentException("Số tài khoản ngân hàng chỉ gồm 6–25 chữ số.");
        }
        if (soTienRut == null || soTienRut.compareTo(MIN_WITHDRAW_VND) < 0) {
            throw new IllegalArgumentException("Số tiền rút tối thiểu là 10.000 VNĐ.");
        }

        HoSoGiangVien gv = getLockedTutor(principal);
        BigDecimal soDuHienTai = gv.getSoDuVi() != null ? gv.getSoDuVi() : BigDecimal.ZERO;
        if (soDuHienTai.compareTo(soTienRut) < 0) {
            throw new IllegalArgumentException("Số dư ví khả dụng không đủ để thực hiện lệnh rút này.");
        }

        // Giữ (trừ trước) số dư ngay khi tạo lệnh để khớp logic duyệt/hoàn tiền của AdminTaiChinhServiceImpl
        gv.setSoDuVi(soDuHienTai.subtract(soTienRut));
        gv.setTenNganHang(tenNganHang);
        gv.setSoTaiKhoanNganHang(soTaiKhoan);
        gv.setTenChuTaiKhoan(tenChuTaiKhoan.toUpperCase());
        hoSoGiangVienRepository.save(gv);

        YeuCauRutTien yc = yeuCauRutTienRepository.save(YeuCauRutTien.builder()
                .giangVien(gv)
                .soTienRut(soTienRut)
                .tenNganHang(tenNganHang)
                .soTaiKhoan(soTaiKhoan)
                .tenChuTaiKhoan(tenChuTaiKhoan.toUpperCase())
                .trangThai(TrangThaiRutTien.CHO_XU_LY)
                .build());

        YeuCauRutTienResponse res = YeuCauRutTienResponse.builder()
                .id(yc.getId())
                .giangVienId(gv.getId())
                .soTienRut(yc.getSoTienRut())
                .soDuViHienTai(gv.getSoDuVi())
                .tenNganHang(yc.getTenNganHang())
                .soTaiKhoan(yc.getSoTaiKhoan())
                .tenChuTaiKhoan(yc.getTenChuTaiKhoan())
                .trangThai(yc.getTrangThai())
                .ngayTao(yc.getNgayTao())
                .build();
        return ResponseEntity.ok(ApiResponse.success("Đã gửi yêu cầu rút tiền thành công! Quản trị viên sẽ đối soát trong 24–48h.", res));
    }

    @PostMapping("/lop-hoc")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> taoLopHocTrucTuyen(
            @RequestBody Map<String, Object> body,
            Principal principal) {
        if (body == null) {
            throw new IllegalArgumentException("Dữ liệu tạo lớp học không được để trống.");
        }
        String tieuDeLop = readString(body.get("tieuDeLop"));
        String lichHoc = readString(body.get("lichHocTrongTuan"));
        String linkPhongHoc = readString(body.get("linkPhongHoc"));
        String moTaLop = readString(body.get("moTaLop"));
        BigDecimal hocPhi = readMoney(body.get("hocPhiMoiHocVien"));
        Long danhMucId = readLong(body.get("danhMucId"));
        Integer siSoToiDa = readInt(body.get("siSoToiDa"), 20);

        if (tieuDeLop.length() < 3 || tieuDeLop.length() > 255) {
            throw new IllegalArgumentException("Tên lớp học phải từ 3 đến 255 ký tự.");
        }
        if (lichHoc.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập lịch học hàng tuần.");
        }
        if (hocPhi == null || hocPhi.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Học phí mỗi học viên không hợp lệ.");
        }
        if (siSoToiDa < 1 || siSoToiDa > 200) {
            throw new IllegalArgumentException("Sĩ số tối đa phải từ 1 đến 200 học viên.");
        }
        if (!linkPhongHoc.isEmpty() && !linkPhongHoc.matches("^https?://.+")) {
            throw new IllegalArgumentException("Link phòng học trực tuyến phải bắt đầu bằng http:// hoặc https://.");
        }

        HoSoGiangVien gv = getLockedTutor(principal);
        DanhMuc danhMuc = danhMucId != null
                ? danhMucRepository.findById(danhMucId)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy môn học/danh mục #" + danhMucId))
                : danhMucRepository.findAllByOrderByThuTuHienThiAsc().stream().findFirst()
                        .orElseThrow(() -> new IllegalStateException("Hệ thống chưa có danh mục môn học."));

        LopHocTrucTuyen saved = lopHocTrucTuyenRepository.save(LopHocTrucTuyen.builder()
                .giangVien(gv)
                .danhMuc(danhMuc)
                .tieuDeLop(tieuDeLop)
                .moTaLop(moTaLop.isEmpty() ? null : moTaLop)
                .siSoToiDa(siSoToiDa)
                .hocPhiMoiHocVien(hocPhi)
                .lichHocTrongTuan(lichHoc)
                .linkPhongHoc(linkPhongHoc.isEmpty() ? null : linkPhongHoc)
                .trangThai(TrangThaiLopHoc.DANG_MO_DANG_KY)
                .build());

        return ResponseEntity.ok(ApiResponse.success("Đã tạo lớp học trực tuyến mới thành công!", Map.of(
                "id", saved.getId(),
                "tieuDeLop", saved.getTieuDeLop(),
                "hocPhiMoiHocVien", saved.getHocPhiMoiHocVien(),
                "trangThai", saved.getTrangThai().name()
        )));
    }

    private static String readString(Object val) {
        return val == null ? "" : val.toString().trim();
    }

    private static BigDecimal readMoney(Object val) {
        if (val == null || val.toString().isBlank()) return null;
        try {
            return new BigDecimal(val.toString().trim()).setScale(0, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Giá trị số tiền không hợp lệ.");
        }
    }

    private static Long readLong(Object val) {
        if (val == null || val.toString().isBlank()) return null;
        try {
            return Long.parseLong(val.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Mã danh mục không hợp lệ.");
        }
    }

    private static int readInt(Object val, int fallback) {
        if (val == null || val.toString().isBlank()) return fallback;
        try {
            return Integer.parseInt(val.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Sĩ số tối đa phải là số nguyên.");
        }
    }
}
