package com.studywithme.service.impl;

import com.studywithme.chat.mongo.CuocTroChuyenMongo;
import com.studywithme.entity.NguoiDung;
import com.studywithme.entity.enums.shared.TrangThaiNguoiDung;
import com.studywithme.entity.enums.shared.VaiTroName;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.NguoiDungRepository;
import com.studywithme.repository.mongo.CuocTroChuyenMongoRepository;
import com.studywithme.repository.mongo.TinNhanMongoRepository;
import com.studywithme.service.AdminNguoiDungService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminNguoiDungServiceImpl implements AdminNguoiDungService {

    private final NguoiDungRepository nguoiDungRepository;
    private final JdbcTemplate jdbcTemplate;
    private final CuocTroChuyenMongoRepository cuocTroChuyenMongoRepository;
    private final TinNhanMongoRepository tinNhanMongoRepository;

    @Override
    @Transactional(readOnly = true)
    public List<NguoiDung> layTatCaNguoiDung() {
        return nguoiDungRepository.findAllByOrderByNgayTaoDesc();
    }

    @Override
    @Transactional
    public void doiTrangThaiNguoiDung(Long id) {
        NguoiDung user = nguoiDungRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người dùng với mã ID: " + id));

        boolean isAdmin = user.getDanhSachVaiTro() != null && user.getDanhSachVaiTro().stream()
                .anyMatch(v -> v.getTenVaiTro() == VaiTroName.ROLE_QUAN_TRI);
        if ("admin@studywithme.vn".equalsIgnoreCase(user.getEmail()) || isAdmin) {
            throw new IllegalStateException("Không thể khóa tài khoản Quản trị viên hệ thống.");
        }

        if (user.getTrangThai() == TrangThaiNguoiDung.HOAT_DONG) {
            user.setTrangThai(TrangThaiNguoiDung.TAM_KHOA);
        } else {
            user.setTrangThai(TrangThaiNguoiDung.HOAT_DONG);
        }
        nguoiDungRepository.save(user);
        log.info("Admin đã đổi trạng thái tài khoản ID #{} ({}) sang: {}", id, user.getEmail(), user.getTrangThai());
    }

    @Override
    @Transactional
    public void xoaNguoiDungVinhVien(Long id, String currentAdminEmail) {
        NguoiDung user = nguoiDungRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người dùng với mã ID: " + id));

        boolean isAdmin = user.getDanhSachVaiTro() != null && user.getDanhSachVaiTro().stream()
                .anyMatch(v -> v.getTenVaiTro() == VaiTroName.ROLE_QUAN_TRI);
        if ("admin@studywithme.vn".equalsIgnoreCase(user.getEmail()) || isAdmin) {
            throw new IllegalStateException("Tuyệt đối không thể xóa tài khoản Quản trị viên của hệ thống.");
        }

        if (currentAdminEmail != null && currentAdminEmail.equalsIgnoreCase(user.getEmail())) {
            throw new IllegalStateException("Bạn không thể tự xóa tài khoản của chính mình khi đang đăng nhập.");
        }

        // Bảo vệ dữ liệu học viên & tài chính: chặn xóa cứng nếu đang có ca học ký quỹ, lệnh rút chờ duyệt hoặc học viên đã ghi danh
        Integer activeStudentEscrow = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM dat_lich_1k1 WHERE hoc_vien_id = ? AND trang_thai IN ('DA_THANH_TOAN_KY_QUY', 'DANG_DIEN_RA')",
                Integer.class, id);
        if (activeStudentEscrow != null && activeStudentEscrow > 0) {
            throw new IllegalStateException("Tài khoản học viên đang có ca học 1-1 đã ký quỹ/đang diễn ra. Hãy dùng chức năng Tạm khóa thay vì xóa vĩnh viễn.");
        }
        List<Long> checkGvIds = jdbcTemplate.queryForList("SELECT id FROM ho_so_giang_vien WHERE nguoi_dung_id = ?", Long.class, id);
        for (Long gvId : checkGvIds) {
            Integer activeTutorEscrow = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM dat_lich_1k1 WHERE giang_vien_id = ? AND trang_thai IN ('DA_THANH_TOAN_KY_QUY', 'DANG_DIEN_RA')",
                    Integer.class, gvId);
            Integer pendingPayouts = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM yeu_cau_rut_tien WHERE giang_vien_id = ? AND trang_thai = 'CHO_XU_LY'",
                    Integer.class, gvId);
            Integer enrolledCourseStudents = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM ghi_danh_khoa_hoc WHERE khoa_hoc_id IN (SELECT id FROM khoa_hoc WHERE giang_vien_id = ?)",
                    Integer.class, gvId);
            Integer enrolledClassStudents = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM dang_ky_lop_hoc WHERE lop_hoc_id IN (SELECT id FROM lop_hoc_truc_tuyen WHERE giang_vien_id = ?)",
                    Integer.class, gvId);
            if ((activeTutorEscrow != null && activeTutorEscrow > 0)
                    || (pendingPayouts != null && pendingPayouts > 0)
                    || (enrolledCourseStudents != null && enrolledCourseStudents > 0)
                    || (enrolledClassStudents != null && enrolledClassStudents > 0)) {
                throw new IllegalStateException("Giảng viên đang có học viên đã ghi danh, ca học ký quỹ hoặc lệnh rút tiền chờ duyệt. Vui lòng Tạm khóa tài khoản thay vì xóa vĩnh viễn.");
            }
        }

        log.info("Bắt đầu quy trình xóa vĩnh viễn tài khoản ID #{}, Email: {} khỏi CSDL...", id, user.getEmail());

        // 1. Xóa dữ liệu học viên & liên kết theo đúng thứ tự khóa ngoại (bảng con trước don_hang)
        List<String> studentBookingCodes = jdbcTemplate.queryForList(
                "SELECT ma_dat_lich FROM dat_lich_1k1 WHERE hoc_vien_id = ?", String.class, id);
        for (String code : studentBookingCodes) {
            if (code != null && !code.isBlank()) {
                jdbcTemplate.update("DELETE FROM thong_bao WHERE noi_dung LIKE ?", "%" + code + "%");
            }
        }
        jdbcTemplate.update("DELETE FROM thong_bao WHERE nguoi_dung_id = ?", id);
        jdbcTemplate.update("DELETE FROM dat_lich_1k1 WHERE hoc_vien_id = ?", id);
        jdbcTemplate.update("DELETE FROM tien_do_bai_hoc WHERE nguoi_dung_id = ?", id);
        jdbcTemplate.update("DELETE FROM ghi_danh_khoa_hoc WHERE nguoi_dung_id = ?", id);
        jdbcTemplate.update("DELETE FROM dang_ky_lop_hoc WHERE hoc_vien_id = ?", id);
        jdbcTemplate.update("DELETE FROM chi_tiet_don_hang WHERE don_hang_id IN (SELECT id FROM don_hang WHERE nguoi_dung_id = ?)", id);
        jdbcTemplate.update("DELETE FROM don_hang WHERE nguoi_dung_id = ?", id);
        jdbcTemplate.update("DELETE FROM danh_sach_yeu_thich WHERE nguoi_dung_id = ?", id);
        jdbcTemplate.update("DELETE FROM danh_gia_nhan_xet WHERE nguoi_dung_id = ?", id);
        jdbcTemplate.update("DELETE FROM nguoi_dung_vai_tro WHERE nguoi_dung_id = ?", id);

        // 2. Nếu người dùng là Giảng viên / Gia sư, dọn sạch hồ sơ, lịch dạy, ca học 1-1 và bài giảng liên quan
        List<Long> gvIds = jdbcTemplate.queryForList("SELECT id FROM ho_so_giang_vien WHERE nguoi_dung_id = ?", Long.class, id);
        for (Long gvId : gvIds) {
            jdbcTemplate.update("DELETE FROM dat_lich_1k1 WHERE giang_vien_id = ?", gvId);
            jdbcTemplate.update("DELETE FROM lich_day_gia_su WHERE giang_vien_id = ?", gvId);
            jdbcTemplate.update("DELETE FROM chung_chi_giang_vien WHERE giang_vien_id = ?", gvId);
            jdbcTemplate.update("DELETE FROM lich_su_vi_tien WHERE giang_vien_id = ?", gvId);
            jdbcTemplate.update("DELETE FROM yeu_cau_rut_tien WHERE giang_vien_id = ?", gvId);
            jdbcTemplate.update("DELETE FROM dang_ky_lop_hoc WHERE lop_hoc_id IN (SELECT id FROM lop_hoc_truc_tuyen WHERE giang_vien_id = ?)", gvId);
            jdbcTemplate.update("DELETE FROM chi_tiet_don_hang WHERE loai_san_pham = 'LOP_HOC_GIA_SU' AND san_pham_id IN (SELECT id FROM lop_hoc_truc_tuyen WHERE giang_vien_id = ?)", gvId);
            jdbcTemplate.update("DELETE FROM lop_hoc_truc_tuyen WHERE giang_vien_id = ?", gvId);

            // Dọn sạch các khóa học của giảng viên
            List<Long> courseIds = jdbcTemplate.queryForList("SELECT id FROM khoa_hoc WHERE giang_vien_id = ?", Long.class, gvId);
            for (Long cId : courseIds) {
                jdbcTemplate.update("DELETE FROM tien_do_bai_hoc WHERE bai_hoc_id IN (SELECT id FROM bai_hoc WHERE chuong_hoc_id IN (SELECT id FROM chuong_hoc WHERE khoa_hoc_id = ?))", cId);
                jdbcTemplate.update("DELETE FROM bai_hoc WHERE chuong_hoc_id IN (SELECT id FROM chuong_hoc WHERE khoa_hoc_id = ?)", cId);
                jdbcTemplate.update("DELETE FROM chuong_hoc WHERE khoa_hoc_id = ?", cId);
                jdbcTemplate.update("DELETE FROM ghi_danh_khoa_hoc WHERE khoa_hoc_id = ?", cId);
                jdbcTemplate.update("DELETE FROM chi_tiet_don_hang WHERE loai_san_pham = 'KHOA_HOC_VIDEO' AND san_pham_id = ?", cId);
                jdbcTemplate.update("DELETE FROM danh_sach_yeu_thich WHERE loai_yeu_thich = 'KHOA_HOC' AND muc_tieu_id = ?", cId);
                jdbcTemplate.update("DELETE FROM danh_gia_nhan_xet WHERE loai_danh_gia = 'KHOA_HOC' AND muc_tieu_id = ?", cId);
                jdbcTemplate.update("DELETE FROM khoa_hoc WHERE id = ?", cId);
            }
            jdbcTemplate.update("DELETE FROM danh_sach_yeu_thich WHERE loai_yeu_thich = 'GIANG_VIEN' AND muc_tieu_id = ?", gvId);
            jdbcTemplate.update("DELETE FROM danh_gia_nhan_xet WHERE loai_danh_gia = 'GIANG_VIEN' AND muc_tieu_id = ?", gvId);
            jdbcTemplate.update("DELETE FROM ho_so_giang_vien WHERE id = ?", gvId);
        }

        // 3. Xóa vĩnh viễn trong bảng nguoi_dung
        jdbcTemplate.update("DELETE FROM nguoi_dung WHERE id = ?", id);

        // 4. Dọn dữ liệu chat MongoDB liên quan (không làm rollback giao dịch SQL nếu MongoDB đang tắt)
        try {
            List<CuocTroChuyenMongo> convs = cuocTroChuyenMongoRepository.findAllByUserId(id);
            for (CuocTroChuyenMongo conv : convs) {
                tinNhanMongoRepository.deleteByCuocTroChuyenId(conv.getId());
            }
            if (!convs.isEmpty()) {
                cuocTroChuyenMongoRepository.deleteAll(convs);
            }
        } catch (Exception ex) {
            log.warn("Không thể dọn dữ liệu chat MongoDB cho người dùng ID #{}: {}", id, ex.getMessage());
        }
        log.info("Đã xóa vĩnh viễn tài khoản ID #{} ({}) khỏi cơ sở dữ liệu thành công.", id, user.getEmail());
    }
}

