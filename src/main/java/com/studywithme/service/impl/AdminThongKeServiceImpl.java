package com.studywithme.service.impl;

import com.studywithme.dto.response.*;
import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.KhoaHoc;
import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.enums.shared.LoaiDanhMuc;
import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import com.studywithme.entity.enums.admin.TrangThaiKhoaHoc;
import com.studywithme.entity.enums.admin.TrangThaiRutTien;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import com.studywithme.repository.*;
import com.studywithme.service.AdminThongKeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AdminThongKeServiceImpl implements AdminThongKeService {

    private static final Pattern CAP1_PATTERN = Pattern.compile("(?u)\\blớp\\s*[1-5]\\b");
    private static final Pattern CAP2_PATTERN = Pattern.compile("(?u)\\blớp\\s*[6-9]\\b");

    private final DonHangRepository donHangRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final KhoaHocRepository khoaHocRepository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final YeuCauRutTienRepository yeuCauRutTienRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final DangKyLopHocRepository dangKyLopHocRepository;
    private final DatLich1k1Repository datLich1k1Repository;

    @Override
    @Transactional(readOnly = true)
    public ThongKeTongQuanResponse layThongKeTongQuan() {
        // 1. KPI Doanh thu (đồng bộ với AdminTaiChinhServiceImpl: đơn hàng đã thanh toán + ca học 1-1 đã ký quỹ/hoàn thành)
        BigDecimal tongDoanhThu = donHangRepository.sumTongDoanhThu(TrangThaiThanhToan.DA_THANH_TOAN);
        if (tongDoanhThu == null) {
            tongDoanhThu = BigDecimal.ZERO;
        }
        List<Object[]> stats1k1 = datLich1k1Repository.sumDoanhThuTheoTrangThaiIn(List.of(
                com.studywithme.entity.enums.hocvien.TrangThaiDatLich.DA_THANH_TOAN_KY_QUY,
                com.studywithme.entity.enums.hocvien.TrangThaiDatLich.DANG_DIEN_RA,
                com.studywithme.entity.enums.hocvien.TrangThaiDatLich.HOAN_THANH));
        if (!stats1k1.isEmpty() && stats1k1.get(0)[0] != null) {
            tongDoanhThu = tongDoanhThu.add((BigDecimal) stats1k1.get(0)[0]);
        }

        // 2. KPI Người dùng
        long tongNguoiDung = nguoiDungRepository.count();

        // 3. KPI Khóa học & Ca học 1-1
        long tongKhoaHocDangHoatDong = khoaHocRepository.countByTrangThai(TrangThaiKhoaHoc.DA_XUAT_BAN);
        long tongCaHoc1k1 = datLich1k1Repository.count();
        long tongGiaSuDaDuyet = hoSoGiangVienRepository.countByTrangThaiDuyet(TrangThaiGiangVien.DA_DUYET);

        // 4. KPI Chờ duyệt
        long hoSoChoDuyet = hoSoGiangVienRepository.countByTrangThaiDuyet(TrangThaiGiangVien.CHO_DUYET);
        long lenhRutTienChoDuyet = yeuCauRutTienRepository.countByTrangThai(TrangThaiRutTien.CHO_XU_LY);
        long khoaHocChoDuyet = khoaHocRepository.countByTrangThai(TrangThaiKhoaHoc.CHO_DUYET);
        long tongYeuCauChoDuyet = hoSoChoDuyet + lenhRutTienChoDuyet + khoaHocChoDuyet;

        // 5. Top Gia sư nổi bật & được đặt học nhiều nhất (gom đếm bằng 2 câu GROUP BY thay vì 2N truy vấn)
        List<HoSoGiangVien> tutors = hoSoGiangVienRepository
                .findByTrangThaiDuyet(TrangThaiGiangVien.DA_DUYET, Pageable.unpaged())
                .getContent();
        Map<Long, Long> soCaHocTheoGv = toCountMap(lopHocTrucTuyenRepository.countGroupByGiangVienId());
        Map<Long, Long> soHocVienTheoGv = toCountMap(dangKyLopHocRepository.countGroupByGiangVienId());
        List<TopGiaSuDto> topGiaSuDtos = new ArrayList<>(tutors.size());
        for (HoSoGiangVien gv : tutors) {
            long soCaHoc = soCaHocTheoGv.getOrDefault(gv.getId(), 0L);
            long soHocVien = soHocVienTheoGv.getOrDefault(gv.getId(), 0L);
            String hoTen = gv.getNguoiDung() != null ? gv.getNguoiDung().getHoTen() : "Gia sư";
            String email = gv.getNguoiDung() != null ? gv.getNguoiDung().getEmail() : "";
            String sdt = gv.getNguoiDung() != null ? gv.getNguoiDung().getSoDienThoai() : "";
            String avatar = gv.getNguoiDung() != null ? gv.getNguoiDung().getAnhDaiDien() : null;
            BigDecimal thuNhap = gv.getSoDuVi() != null ? gv.getSoDuVi() : BigDecimal.ZERO;

            topGiaSuDtos.add(TopGiaSuDto.builder()
                    .id(gv.getId())
                    .nguoiDungId(gv.getNguoiDung() != null ? gv.getNguoiDung().getId() : null)
                    .hoTen(hoTen)
                    .email(email)
                    .soDienThoai(sdt)
                    .tieuDeChuyenMon(gv.getTieuDeChuyenMon() != null ? gv.getTieuDeChuyenMon() : "Gia sư chuyên môn")
                    .anhDaiDien(avatar)
                    .soCaHoc(soCaHoc)
                    .soHocVienDangKy(soHocVien)
                    .tongThuNhapUocTinh(thuNhap)
                    .diemDanhGia(5.0)
                    .build());
        }
        topGiaSuDtos.sort(Comparator.comparingLong(TopGiaSuDto::getSoHocVienDangKy)
                .thenComparingLong(TopGiaSuDto::getSoCaHoc)
                .reversed());
        if (topGiaSuDtos.size() > 5) {
            topGiaSuDtos = new ArrayList<>(topGiaSuDtos.subList(0, 5));
        }

        // 6. Danh sách 5 Ca học 1-1 mới nhất (lấy TOP 5 trực tiếp từ DB thay vì findAll)
        List<LopHocTrucTuyen> topLop = lopHocTrucTuyenRepository.findTop5ByOrderByNgayTaoDesc();
        Map<Long, Long> soHvTheoLop = topLop.isEmpty()
                ? Map.of()
                : toCountMap(dangKyLopHocRepository.countGroupByLopHocIdIn(
                        topLop.stream().map(LopHocTrucTuyen::getId).toList()));
        List<CaHoc1k1DashboardDto> caHocDtos = new ArrayList<>(topLop.size());
        for (LopHocTrucTuyen lop : topLop) {
            String tenGv = (lop.getGiangVien() != null && lop.getGiangVien().getNguoiDung() != null)
                    ? lop.getGiangVien().getNguoiDung().getHoTen()
                    : "Gia sư";
            String emailGv = (lop.getGiangVien() != null && lop.getGiangVien().getNguoiDung() != null)
                    ? lop.getGiangVien().getNguoiDung().getEmail()
                    : "";
            String tenDm = lop.getDanhMuc() != null ? lop.getDanhMuc().getTenDanhMuc() : "Tổng hợp";
            int soHv = soHvTheoLop.getOrDefault(lop.getId(), 0L).intValue();

            caHocDtos.add(CaHoc1k1DashboardDto.builder()
                    .id(lop.getId())
                    .tieuDeLop(lop.getTieuDeLop())
                    .tenGiaSu(tenGv)
                    .emailGiaSu(emailGv)
                    .tenDanhMuc(tenDm)
                    .hocPhi(lop.getHocPhiMoiHocVien())
                    .lichHocTrongTuan(lop.getLichHocTrongTuan())
                    .linkPhongHoc(lop.getLinkPhongHoc())
                    .trangThai(lop.getTrangThai() != null ? lop.getTrangThai().name() : "DANG_MO_DANG_KY")
                    .siSoToiDa(lop.getSiSoToiDa())
                    .soHocVienHienTai(soHv)
                    .ngayBatDau(lop.getNgayBatDau())
                    .build());
        }

        // 7. Top Khóa học đã xuất bản
        List<KhoaHoc> topKhoaHocEntities = khoaHocRepository.findTop5ByTrangThaiOrderByTongSoHocVienDesc(TrangThaiKhoaHoc.DA_XUAT_BAN);
        List<TopKhoaHocDto> topKhoaHocDtos = new ArrayList<>();
        for (KhoaHoc k : topKhoaHocEntities) {
            BigDecimal giaHienTai = k.getGiaKhuyenMai() != null
                    ? k.getGiaKhuyenMai()
                    : (k.getGiaGoc() != null ? k.getGiaGoc() : BigDecimal.ZERO);
            int soHocVien = k.getTongSoHocVien() != null ? k.getTongSoHocVien() : 0;
            BigDecimal doanhThuUocTinh = giaHienTai.multiply(BigDecimal.valueOf(soHocVien));

            String tenGV = (k.getGiangVien() != null && k.getGiangVien().getNguoiDung() != null)
                    ? k.getGiangVien().getNguoiDung().getHoTen()
                    : "Giảng viên";

            topKhoaHocDtos.add(TopKhoaHocDto.builder()
                    .id(k.getId())
                    .tieuDe(k.getTieuDe())
                    .duongDanSlug(k.getDuongDanSlug())
                    .anhDaiDien(k.getAnhDaiDienKhoaHoc())
                    .tenGiangVien(tenGV)
                    .giaGoc(k.getGiaGoc())
                    .giaHienTai(giaHienTai)
                    .soHocVien(soHocVien)
                    .tongDoanhThuUocTinh(doanhThuUocTinh)
                    .build());
        }

        // 8. 5 Hồ sơ giảng viên mới nộp gần nhất
        List<HoSoGiangVien> giangVienMoiEntities = hoSoGiangVienRepository.findTop5ByOrderByNgayTaoDesc();
        List<GiangVienMoiDto> giangVienMoiDtos = new ArrayList<>();
        for (HoSoGiangVien gv : giangVienMoiEntities) {
            String hoTen = gv.getNguoiDung() != null ? gv.getNguoiDung().getHoTen() : "Chưa cập nhật";
            String email = gv.getNguoiDung() != null ? gv.getNguoiDung().getEmail() : "";
            String sdt = gv.getNguoiDung() != null ? gv.getNguoiDung().getSoDienThoai() : "";
            String avatar = gv.getNguoiDung() != null ? gv.getNguoiDung().getAnhDaiDien() : null;

            giangVienMoiDtos.add(GiangVienMoiDto.builder()
                    .id(gv.getId())
                    .nguoiDungId(gv.getNguoiDung() != null ? gv.getNguoiDung().getId() : null)
                    .hoTen(hoTen)
                    .email(email)
                    .soDienThoai(sdt)
                    .tieuDeChuyenMon(gv.getTieuDeChuyenMon())
                    .anhDaiDien(avatar)
                    .trangThaiDuyet(gv.getTrangThaiDuyet() != null ? gv.getTrangThaiDuyet().name() : "CHO_DUYET")
                    .ngayDangKy(gv.getNgayTao())
                    .build());
        }

        return ThongKeTongQuanResponse.builder()
                .tongDoanhThu(tongDoanhThu)
                .tongNguoiDung(tongNguoiDung)
                .tongKhoaHocDangHoatDong(tongKhoaHocDangHoatDong)
                .tongCaHoc1k1(tongCaHoc1k1)
                .tongGiaSuDaDuyet(tongGiaSuDaDuyet)
                .lenhRutTienChoDuyet(lenhRutTienChoDuyet)
                .hoSoGiangVienChoDuyet(hoSoChoDuyet)
                .tongYeuCauChoDuyet(tongYeuCauChoDuyet)
                .topGiaSu(topGiaSuDtos)
                .caHocGanDay(caHocDtos)
                .topKhoaHoc(topKhoaHocDtos)
                .giangVienMoi(giangVienMoiDtos)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DoanhThuThangResponse layDoanhThuTheoNam(Integer nam) {
        int targetYear = (nam != null && nam >= 2000 && nam <= 2100) ? nam : LocalDate.now().getYear();
        LocalDateTime startOfYear = LocalDate.of(targetYear, 1, 1).atStartOfDay();
        LocalDateTime startOfNextYear = LocalDate.of(targetYear + 1, 1, 1).atStartOfDay();

        Map<Integer, BigDecimal> doanhThuTheoThang = new HashMap<>();
        for (Object[] row : donHangRepository.sumDoanhThuTheoThang(
                TrangThaiThanhToan.DA_THANH_TOAN, startOfYear, startOfNextYear)) {
            if (row[0] != null) {
                int month = ((Number) row[0]).intValue();
                BigDecimal amount = row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO;
                doanhThuTheoThang.put(month, amount);
            }
        }

        List<DoanhThuThangResponse.ThangDoanhThu> danhSachThang = new ArrayList<>(12);
        BigDecimal tongDoanhThuNam = BigDecimal.ZERO;
        for (int m = 1; m <= 12; m++) {
            BigDecimal dt = doanhThuTheoThang.getOrDefault(m, BigDecimal.ZERO);
            tongDoanhThuNam = tongDoanhThuNam.add(dt);
            danhSachThang.add(DoanhThuThangResponse.ThangDoanhThu.builder()
                    .thang(m)
                    .nhanThang("Thg " + m)
                    .doanhThu(dt)
                    .build());
        }

        return DoanhThuThangResponse.builder()
                .nam(targetYear)
                .tongDoanhThuNam(tongDoanhThuNam)
                .danhSachThang(danhSachThang)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TyLeDanhMucResponse layTyLeTheoDanhMuc() {
        // Phân loại thành 4 nhóm theo yêu cầu:
        // 1. Cấp 1 (Tiểu học)
        // 2. Cấp 2 (THCS)
        // 3. Cấp 3 (THPT)
        // 4. Ngoại ngữ (IELTS/TOEIC)
        long countCap1 = 0;
        long countCap2 = 0;
        long countCap3 = 0;
        long countNgoaiNgu = 0;

        List<KhoaHoc> allKhoaHoc = khoaHocRepository.findByTrangThaiOrderByNgayTaoDesc(TrangThaiKhoaHoc.DA_XUAT_BAN);
        for (KhoaHoc k : allKhoaHoc) {
            int students = (k.getTongSoHocVien() != null && k.getTongSoHocVien() > 0) ? k.getTongSoHocVien() : 1;
            String textToSearch = (k.getTieuDe() + " " + (k.getThePhanLoai() != null ? k.getThePhanLoai() : ""))
                    .toLowerCase();
            if (k.getDanhMuc() != null) {
                textToSearch += " " + (k.getDanhMuc().getTenDanhMuc() != null ? k.getDanhMuc().getTenDanhMuc() : "")
                        + " "
                        + (k.getDanhMuc().getDuongDanSlug() != null ? k.getDanhMuc().getDuongDanSlug() : "");
                if (k.getDanhMuc().getLoaiDanhMuc() == LoaiDanhMuc.CHUNG_CHI_NGOAI_NGU) {
                    countNgoaiNgu += students;
                    continue;
                }
            }

            if (textToSearch.contains("ielts") || textToSearch.contains("toeic") || textToSearch.contains("tiếng anh")
                    || textToSearch.contains("ngoại ngữ")) {
                countNgoaiNgu += students;
            } else if (textToSearch.contains("tiểu học") || textToSearch.contains("cấp 1")
                    || CAP1_PATTERN.matcher(textToSearch).find()) {
                countCap1 += students;
            } else if (textToSearch.contains("thcs") || textToSearch.contains("cấp 2")
                    || textToSearch.contains("vào 10") || CAP2_PATTERN.matcher(textToSearch).find()) {
                countCap2 += students;
            } else {
                // Mặc định hoặc Cấp 3 / THPT
                countCap3 += students;
            }
        }

        long tongLuot = countCap1 + countCap2 + countCap3 + countNgoaiNgu;
        double tyLeCap1 = 0.0;
        double tyLeCap2 = 0.0;
        double tyLeCap3 = 0.0;
        double tyLeNgoaiNgu = 0.0;

        if (tongLuot > 0) {
            tyLeCap1 = round((double) countCap1 * 100 / tongLuot);
            tyLeCap2 = round((double) countCap2 * 100 / tongLuot);
            tyLeCap3 = round((double) countCap3 * 100 / tongLuot);
            tyLeNgoaiNgu = countNgoaiNgu > 0 ? Math.max(0.0, round(100.0 - (tyLeCap1 + tyLeCap2 + tyLeCap3))) : 0.0;
        }

        List<TyLeDanhMucResponse.NhomDanhMucItem> danhSachTyLe = new ArrayList<>();
        danhSachTyLe.add(TyLeDanhMucResponse.NhomDanhMucItem.builder()
                .maNhom("CAP_1")
                .tenNhom("Tiểu học (Cấp 1)")
                .soLuongHocVien(countCap1)
                .tyLePhanTram(tyLeCap1)
                .mauSac("#00A5DF") // Accent Cyan Primary
                .build());

        danhSachTyLe.add(TyLeDanhMucResponse.NhomDanhMucItem.builder()
                .maNhom("CAP_2")
                .tenNhom("THCS (Cấp 2)")
                .soLuongHocVien(countCap2)
                .tyLePhanTram(tyLeCap2)
                .mauSac("#1C699A") // Accent Navy Secondary
                .build());

        danhSachTyLe.add(TyLeDanhMucResponse.NhomDanhMucItem.builder()
                .maNhom("CAP_3")
                .tenNhom("THPT (Cấp 3)")
                .soLuongHocVien(countCap3)
                .tyLePhanTram(tyLeCap3)
                .mauSac("#FF6D20") // Accent Coral Tertiary
                .build());

        danhSachTyLe.add(TyLeDanhMucResponse.NhomDanhMucItem.builder()
                .maNhom("NGOAI_NGU")
                .tenNhom("Ngoại ngữ (IELTS / TOEIC)")
                .soLuongHocVien(countNgoaiNgu)
                .tyLePhanTram(tyLeNgoaiNgu)
                .mauSac("#10B981") // Status Success Green
                .build());

        return TyLeDanhMucResponse.builder()
                .tongLuotHocVien(tongLuot)
                .danhSachTyLe(danhSachTyLe)
                .build();
    }

    private Map<Long, Long> toCountMap(List<Object[]> rows) {
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : rows) {
            if (row[0] != null) {
                result.put(((Number) row[0]).longValue(), row[1] != null ? ((Number) row[1]).longValue() : 0L);
            }
        }
        return result;
    }

    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
