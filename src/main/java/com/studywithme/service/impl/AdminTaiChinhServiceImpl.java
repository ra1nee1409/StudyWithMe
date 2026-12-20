package com.studywithme.service.impl;

import com.studywithme.dto.response.DongTienGiaoDichDto;
import com.studywithme.dto.response.ThongKeDongTienResponse;
import com.studywithme.dto.response.ThongKeRutTienResponse;
import com.studywithme.dto.response.YeuCauRutTienResponse;
import com.studywithme.entity.*;
import com.studywithme.entity.enums.admin.LoaiGiaoDichVi;
import com.studywithme.entity.enums.admin.TrangThaiRutTien;
import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import com.studywithme.exception.ResourceNotFoundException;
import com.studywithme.repository.*;
import com.studywithme.service.AdminTaiChinhService;
import com.studywithme.service.CauHinhHeThongService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminTaiChinhServiceImpl implements AdminTaiChinhService {

    private final YeuCauRutTienRepository yeuCauRutTienRepository;
    private final HoSoGiangVienRepository hoSoGiangVienRepository;
    private final LichSuViTienRepository lichSuViTienRepository;
    private final DonHangRepository donHangRepository;
    private final KhoaHocRepository khoaHocRepository;
    private final LopHocTrucTuyenRepository lopHocTrucTuyenRepository;
    private final DatLich1k1Repository datLich1k1Repository;
    private final CauHinhHeThongService cauHinhHeThongService;

    @Override
    @Transactional(readOnly = true)
    public List<YeuCauRutTienResponse> layDanhSachYeuCauRutTien(TrangThaiRutTien trangThai) {
        List<YeuCauRutTien> list = (trangThai == null)
                ? yeuCauRutTienRepository.findAllByOrderByNgayTaoDesc()
                : yeuCauRutTienRepository.findByTrangThaiOrderByNgayTaoDesc(trangThai);

        return list.stream().map(this::mapToResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ThongKeRutTienResponse layThongKeRutTien() {
        BigDecimal tongTienChoXuLy = BigDecimal.ZERO;
        long soLenhChoXuLy = 0;
        BigDecimal tongTienDaChuyen = BigDecimal.ZERO;
        long soLenhDaChuyen = 0;
        long soLenhTuChoi = 0;
        long tongSoLenh = 0;

        for (Object[] row : yeuCauRutTienRepository.thongKeTheoTrangThai()) {
            TrangThaiRutTien tt = (TrangThaiRutTien) row[0];
            long count = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            BigDecimal sum = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
            tongSoLenh += count;
            if (tt == TrangThaiRutTien.CHO_XU_LY) {
                soLenhChoXuLy = count;
                tongTienChoXuLy = sum;
            } else if (tt == TrangThaiRutTien.DA_CHUYEN_TIEN) {
                soLenhDaChuyen = count;
                tongTienDaChuyen = sum;
            } else if (tt == TrangThaiRutTien.TU_CHOI) {
                soLenhTuChoi = count;
            }
        }

        return ThongKeRutTienResponse.builder()
                .tongTienChoXuLy(tongTienChoXuLy)
                .soLenhChoXuLy(soLenhChoXuLy)
                .tongTienDaChuyen(tongTienDaChuyen)
                .soLenhDaChuyen(soLenhDaChuyen)
                .soLenhTuChoi(soLenhTuChoi)
                .tongSoLenh(tongSoLenh)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public YeuCauRutTienResponse layChiTietYeuCau(Long id) {
        YeuCauRutTien yc = yeuCauRutTienRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu rút tiền với mã ID: " + id));
        return mapToResponse(yc);
    }

    @Override
    @Transactional
    public YeuCauRutTienResponse xacNhanChuyenTien(Long id, String ghiChuAdmin) {
        YeuCauRutTien yc = yeuCauRutTienRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu rút tiền với mã ID: " + id));

        if (yc.getTrangThai() != TrangThaiRutTien.CHO_XU_LY) {
            throw new IllegalStateException("Lệnh rút tiền này đã được xử lý trước đó, không thể xác nhận lại.");
        }

        yc.setTrangThai(TrangThaiRutTien.DA_CHUYEN_TIEN);
        yc.setNgayXuLy(LocalDateTime.now());
        yc.setGhiChuAdmin(
                ghiChuAdmin != null && !ghiChuAdmin.isBlank() ? ghiChuAdmin : "Đã hoàn tất chuyển khoản thành công.");
        yc = yeuCauRutTienRepository.save(yc);

        // Ghi nhận sổ cái ví tiền (khóa dòng hồ sơ gia sư để đảm bảo số dư nhất quán)
        HoSoGiangVien gv = yc.getGiangVien() != null
                ? hoSoGiangVienRepository.findByIdForUpdate(yc.getGiangVien().getId()).orElse(yc.getGiangVien())
                : null;
        if (gv != null && yc.getSoTienRut() != null) {
            BigDecimal soDuHienTai = gv.getSoDuVi() != null ? gv.getSoDuVi() : BigDecimal.ZERO;
            LichSuViTien lichSu = LichSuViTien.builder()
                    .giangVien(gv)
                    .soTienBienDong(yc.getSoTienRut().negate())
                    .soDuTruoc(soDuHienTai)
                    .soDuSau(soDuHienTai) // Số dư đã bị giữ từ khi tạo lệnh rút
                    .loaiGiaoDich(LoaiGiaoDichVi.RUT_TIEN_VE_NGAN_HANG)
                    .maThamChieu(yc.getId())
                    .moTaGiaoDich("Giải ngân thành công lệnh rút tiền #" + yc.getId() + " về tài khoản "
                            + yc.getTenNganHang() + " - " + yc.getSoTaiKhoan())
                    .build();
            lichSuViTienRepository.save(lichSu);
        }

        return mapToResponse(yc);
    }

    @Override
    @Transactional
    public YeuCauRutTienResponse tuChoiRutTien(Long id, String lyDoTuChoi) {
        if (lyDoTuChoi == null || lyDoTuChoi.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập lý do từ chối yêu cầu rút tiền.");
        }
        YeuCauRutTien yc = yeuCauRutTienRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu rút tiền với mã ID: " + id));

        if (yc.getTrangThai() != TrangThaiRutTien.CHO_XU_LY) {
            throw new IllegalStateException("Lệnh rút tiền này đã được xử lý trước đó, không thể từ chối lại.");
        }

        HoSoGiangVien gvRef = yc.getGiangVien();
        BigDecimal soTienHoan = yc.getSoTienRut() != null ? yc.getSoTienRut() : BigDecimal.ZERO;
        if (gvRef != null && soTienHoan.compareTo(BigDecimal.ZERO) > 0) {
            HoSoGiangVien gv = hoSoGiangVienRepository.findByIdForUpdate(gvRef.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ giảng viên."));
            BigDecimal soDuHienTai = gv.getSoDuVi() != null ? gv.getSoDuVi() : BigDecimal.ZERO;
            BigDecimal soDuMoi = soDuHienTai.add(soTienHoan);

            gv.setSoDuVi(soDuMoi);
            hoSoGiangVienRepository.save(gv);

            LichSuViTien ls = LichSuViTien.builder()
                    .giangVien(gv)
                    .soTienBienDong(soTienHoan)
                    .soDuTruoc(soDuHienTai)
                    .soDuSau(soDuMoi)
                    .loaiGiaoDich(LoaiGiaoDichVi.HOAN_TIEN)
                    .maThamChieu(yc.getId())
                    .moTaGiaoDich("Hoàn tiền yêu cầu rút #" + yc.getId() + " bị từ chối: " + lyDoTuChoi.trim())
                    .build();
            lichSuViTienRepository.save(ls);
        }

        yc.setTrangThai(TrangThaiRutTien.TU_CHOI);
        yc.setNgayXuLy(LocalDateTime.now());
        yc.setGhiChuAdmin(lyDoTuChoi.trim());
        yc = yeuCauRutTienRepository.save(yc);

        return mapToResponse(yc);
    }

    @Override
    @Transactional(readOnly = true)
    public ThongKeDongTienResponse layThongKeDongTien() {
        // 1. Tổng tiền vào từ các đơn hàng đã thanh toán + ca học 1-1 đã ký quỹ / hoàn thành (SQL aggregate)
        BigDecimal tongTienDonHang = donHangRepository.sumTongDoanhThu(TrangThaiThanhToan.DA_THANH_TOAN);
        if (tongTienDonHang == null) tongTienDonHang = BigDecimal.ZERO;
        long soDonHangThanhCong = donHangRepository.countByTrangThaiThanhToan(TrangThaiThanhToan.DA_THANH_TOAN);

        BigDecimal tongTien1k1 = BigDecimal.ZERO;
        BigDecimal phiSan1k1 = BigDecimal.ZERO;
        long soCa1k1ThanhCong = 0;
        List<Object[]> stats1k1 = datLich1k1Repository.sumDoanhThuTheoTrangThaiIn(List.of(
                com.studywithme.entity.enums.hocvien.TrangThaiDatLich.DA_THANH_TOAN_KY_QUY,
                com.studywithme.entity.enums.hocvien.TrangThaiDatLich.DANG_DIEN_RA,
                com.studywithme.entity.enums.hocvien.TrangThaiDatLich.HOAN_THANH));
        if (!stats1k1.isEmpty()) {
            Object[] row1k1 = stats1k1.get(0);
            tongTien1k1 = row1k1[0] != null ? (BigDecimal) row1k1[0] : BigDecimal.ZERO;
            phiSan1k1 = row1k1[1] != null ? (BigDecimal) row1k1[1] : BigDecimal.ZERO;
            soCa1k1ThanhCong = row1k1[2] != null ? ((Number) row1k1[2]).longValue() : 0L;
        }
        BigDecimal tongTienVao = tongTienDonHang.add(tongTien1k1);

        // 2. Tổng tiền ra từ các lệnh rút tiền đã chuyển khoản
        BigDecimal tongTienRa = BigDecimal.ZERO;
        long soLenhRutThanhCong = 0;
        for (Object[] row : yeuCauRutTienRepository.thongKeTheoTrangThai()) {
            if (row[0] == TrangThaiRutTien.DA_CHUYEN_TIEN) {
                soLenhRutThanhCong = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                tongTienRa = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
                break;
            }
        }

        // 3. Phí nền tảng giữ lại (đơn hàng theo cấu hình động + phí sàn thực tế lưu trên từng ca 1-1)
        BigDecimal heSoSan = cauHinhHeThongService.layHeSoHoaHongSan();
        BigDecimal loiNhuanSan = tongTienDonHang.multiply(heSoSan).add(phiSan1k1);

        // 4. Tổng số dư ví hiện có của các giảng viên
        BigDecimal tongSoDuViGiangVien = hoSoGiangVienRepository.sumTongSoDuVi();
        if (tongSoDuViGiangVien == null) tongSoDuViGiangVien = BigDecimal.ZERO;

        return ThongKeDongTienResponse.builder()
                .tongTienVao(tongTienVao)
                .tongTienRa(tongTienRa)
                .loiNhuanSan(loiNhuanSan)
                .tongSoDuViGiangVien(tongSoDuViGiangVien)
                .soDonHangThanhCong(soDonHangThanhCong + soCa1k1ThanhCong)
                .soLenhRutThanhCong(soLenhRutThanhCong)
                .tongSoGiaoDich(soDonHangThanhCong + soCa1k1ThanhCong + soLenhRutThanhCong)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DongTienGiaoDichDto> layDanhSachDongTien(String loaiFilter, String phanLoaiFilter, String keyword) {
        List<DongTienGiaoDichDto> danhSach = new ArrayList<>();
        boolean includeOrders = loaiFilter == null || loaiFilter.isBlank()
                || loaiFilter.equalsIgnoreCase("TAT_CA") || loaiFilter.equalsIgnoreCase("TIEN_VAO");
        boolean includePayouts = loaiFilter == null || loaiFilter.isBlank()
                || loaiFilter.equalsIgnoreCase("TAT_CA") || loaiFilter.equalsIgnoreCase("TIEN_RA");

        // 1. Thu thập TIỀN VÀO từ Đơn Hàng (chỉ tải tên các khóa học/lớp học thực sự có trong đơn hàng)
        if (includeOrders) {
            List<DonHang> allOrders = donHangRepository.findAllByOrderByNgayTaoDonDesc();
            Set<Long> courseIds = new HashSet<>();
            Set<Long> classIds = new HashSet<>();
            for (DonHang dh : allOrders) {
                if (dh.getDanhSachChiTiet() != null && !dh.getDanhSachChiTiet().isEmpty()) {
                    ChiTietDonHang firstItem = dh.getDanhSachChiTiet().get(0);
                    if (firstItem.getSanPhamId() != null) {
                        if (firstItem.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                            courseIds.add(firstItem.getSanPhamId());
                        } else {
                            classIds.add(firstItem.getSanPhamId());
                        }
                    }
                }
            }

            Map<Long, String> tenKhoaHocMap = new HashMap<>();
            if (!courseIds.isEmpty()) {
                for (Object[] row : khoaHocRepository.findIdAndTieuDeByIdIn(courseIds)) {
                    tenKhoaHocMap.put(((Number) row[0]).longValue(), (String) row[1]);
                }
            }
            Map<Long, String> tenLopHocMap = new HashMap<>();
            if (!classIds.isEmpty()) {
                for (Object[] row : lopHocTrucTuyenRepository.findIdAndTieuDeByIdIn(classIds)) {
                    tenLopHocMap.put(((Number) row[0]).longValue(), (String) row[1]);
                }
            }

            BigDecimal tyLeSan = cauHinhHeThongService.layTyLeHoaHongSan();
            BigDecimal heSoSan = tyLeSan.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
            BigDecimal heSoGv = BigDecimal.ONE.subtract(heSoSan);
            BigDecimal tyLeGv = BigDecimal.valueOf(100).subtract(tyLeSan);

            for (DonHang dh : allOrders) {
                String tenSp = "Đăng ký học trực tuyến";
                String phanLoai = "KHOA_HOC";

                if (dh.getDanhSachChiTiet() != null && !dh.getDanhSachChiTiet().isEmpty()) {
                    ChiTietDonHang firstItem = dh.getDanhSachChiTiet().get(0);
                    if (firstItem.getLoaiSanPham() == LoaiSanPhamDonHang.KHOA_HOC_VIDEO) {
                        phanLoai = "KHOA_HOC";
                        tenSp = tenKhoaHocMap.getOrDefault(firstItem.getSanPhamId(), "Khóa học video #" + firstItem.getSanPhamId());
                    } else {
                        phanLoai = "GIA_SU";
                        tenSp = tenLopHocMap.getOrDefault(firstItem.getSanPhamId(), "Lớp học gia sư #" + firstItem.getSanPhamId());
                    }
                    if (dh.getDanhSachChiTiet().size() > 1) {
                        tenSp += " (+" + (dh.getDanhSachChiTiet().size() - 1) + " sản phẩm khác)";
                    }
                }

                BigDecimal tongTien = dh.getTongTienThanhToan() != null ? dh.getTongTienThanhToan() : BigDecimal.ZERO;
                boolean daThanhToan = dh.getTrangThaiThanhToan() == TrangThaiThanhToan.DA_THANH_TOAN;
                BigDecimal phiSan = daThanhToan ? tongTien.multiply(heSoSan) : BigDecimal.ZERO;
                BigDecimal tienGiangVien = daThanhToan ? tongTien.multiply(heSoGv) : BigDecimal.ZERO;

                DongTienGiaoDichDto dto = DongTienGiaoDichDto.builder()
                        .maGiaoDich(dh.getMaDonHang())
                        .loaiDongTien("TIEN_VAO")
                        .phanLoaiDichVu(phanLoai)
                        .tenDichVu(tenSp)
                        .nguoiThucHien(dh.getNguoiDung() != null ? dh.getNguoiDung().getHoTen() : "Khách vãng lai")
                        .emailNguoiThucHien(dh.getNguoiDung() != null ? dh.getNguoiDung().getEmail() : "N/A")
                        .vaiTro("HOC_VIEN")
                        .tongTien(tongTien)
                        .phiSan(phiSan)
                        .tienGiangVien(tienGiangVien)
                        .phuongThuc(dh.getPhuongThucThanhToan() != null ? dh.getPhuongThucThanhToan().name() : "PAYOS")
                        .trangThai(dh.getTrangThaiThanhToan() != null ? dh.getTrangThaiThanhToan().name() : "CHO_THANH_TOAN")
                        .thoiGian(dh.getNgayThanhToan() != null ? dh.getNgayThanhToan() : dh.getNgayTaoDon())
                        .moTa("Học viên nộp tiền mua " + (phanLoai.equals("KHOA_HOC") ? "khóa học" : "lớp gia sư") + " (Sàn nhận " + tyLeSan + "%, GV nhận " + tyLeGv + "%)")
                        .build();

                danhSach.add(dto);
            }
        }

        // 2. Thu thập TIỀN RA từ Yêu Cầu Rút Tiền của Giảng viên (Payouts)
        if (includePayouts) {
            List<YeuCauRutTien> allPayouts = yeuCauRutTienRepository.findAllByOrderByNgayTaoDesc();
            for (YeuCauRutTien yc : allPayouts) {
                String tenGv = (yc.getGiangVien() != null && yc.getGiangVien().getNguoiDung() != null)
                        ? yc.getGiangVien().getNguoiDung().getHoTen() : "Giảng viên #" + (yc.getGiangVien() != null ? yc.getGiangVien().getId() : "");
                String emailGv = (yc.getGiangVien() != null && yc.getGiangVien().getNguoiDung() != null)
                        ? yc.getGiangVien().getNguoiDung().getEmail() : "N/A";

                BigDecimal soTien = yc.getSoTienRut() != null ? yc.getSoTienRut() : BigDecimal.ZERO;

                DongTienGiaoDichDto dto = DongTienGiaoDichDto.builder()
                        .maGiaoDich("RUT-" + yc.getId())
                        .loaiDongTien("TIEN_RA")
                        .phanLoaiDichVu("RUT_TIEN")
                        .tenDichVu("Rút tiền về " + (yc.getTenNganHang() != null ? yc.getTenNganHang() : "Ngân hàng") + " (" + yc.getSoTaiKhoan() + ")")
                        .nguoiThucHien(tenGv)
                        .emailNguoiThucHien(emailGv)
                        .vaiTro("GIANG_VIEN")
                        .tongTien(soTien)
                        .phiSan(BigDecimal.ZERO)
                        .tienGiangVien(soTien)
                        .phuongThuc("CHUYEN_KHOAN_NGAN_HANG")
                        .trangThai(yc.getTrangThai() != null ? yc.getTrangThai().name() : "CHO_XU_LY")
                        .thoiGian(yc.getNgayXuLy() != null ? yc.getNgayXuLy() : yc.getNgayTao())
                        .moTa("Giải ngân thu nhập về tài khoản: " + yc.getTenChuTaiKhoan() + " - " + yc.getTenNganHang())
                        .build();

                danhSach.add(dto);
            }
        }

        // 3. Sắp xếp thứ tự thời gian mới nhất lên đầu
        danhSach.sort((a, b) -> {
            if (a.getThoiGian() == null && b.getThoiGian() == null)
                return 0;
            if (a.getThoiGian() == null)
                return 1;
            if (b.getThoiGian() == null)
                return -1;
            return b.getThoiGian().compareTo(a.getThoiGian());
        });

        // 4. Áp dụng bộ lọc (Filter)
        return danhSach.stream()
                .filter(item -> {
                    if (loaiFilter != null && !loaiFilter.isBlank() && !loaiFilter.equalsIgnoreCase("TAT_CA")) {
                        if (!item.getLoaiDongTien().equalsIgnoreCase(loaiFilter))
                            return false;
                    }

                    if (phanLoaiFilter != null && !phanLoaiFilter.isBlank()
                            && !phanLoaiFilter.equalsIgnoreCase("TAT_CA")) {
                        if (!item.getPhanLoaiDichVu().equalsIgnoreCase(phanLoaiFilter))
                            return false;
                    }

                    if (keyword != null && !keyword.isBlank()) {
                        String kw = keyword.toLowerCase().trim();
                        boolean matchMa = item.getMaGiaoDich() != null
                                && item.getMaGiaoDich().toLowerCase().contains(kw);
                        boolean matchTen = item.getNguoiThucHien() != null
                                && item.getNguoiThucHien().toLowerCase().contains(kw);
                        boolean matchEmail = item.getEmailNguoiThucHien() != null
                                && item.getEmailNguoiThucHien().toLowerCase().contains(kw);
                        boolean matchDichVu = item.getTenDichVu() != null
                                && item.getTenDichVu().toLowerCase().contains(kw);
                        return matchMa || matchTen || matchEmail || matchDichVu;
                    }

                    return true;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DonHang> layTatCaDonHang() {
        return donHangRepository.findAllByOrderByNgayTaoDonDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LichSuViTien> layTatCaLichSuVi() {
        return lichSuViTienRepository.findAllByOrderByNgayTaoDesc();
    }

    private YeuCauRutTienResponse mapToResponse(YeuCauRutTien yc) {
        String hoTen = "N/A";
        String email = "N/A";
        String soDienThoai = "N/A";
        String anhDaiDien = null;
        BigDecimal soDuHienTai = BigDecimal.ZERO;

        if (yc.getGiangVien() != null) {
            soDuHienTai = yc.getGiangVien().getSoDuVi() != null ? yc.getGiangVien().getSoDuVi() : BigDecimal.ZERO;
            if (yc.getGiangVien().getNguoiDung() != null) {
                hoTen = yc.getGiangVien().getNguoiDung().getHoTen();
                email = yc.getGiangVien().getNguoiDung().getEmail();
                soDienThoai = yc.getGiangVien().getNguoiDung().getSoDienThoai();
                anhDaiDien = yc.getGiangVien().getNguoiDung().getAnhDaiDien();
            }
        }

        return YeuCauRutTienResponse.builder()
                .id(yc.getId())
                .giangVienId(yc.getGiangVien() != null ? yc.getGiangVien().getId() : null)
                .tenGiangVien(hoTen)
                .emailGiangVien(email)
                .soDienThoai(soDienThoai)
                .anhDaiDien(anhDaiDien)
                .soTienRut(yc.getSoTienRut())
                .soDuViHienTai(soDuHienTai)
                .tenNganHang(yc.getTenNganHang())
                .soTaiKhoan(yc.getSoTaiKhoan())
                .tenChuTaiKhoan(yc.getTenChuTaiKhoan())
                .trangThai(yc.getTrangThai())
                .ngayTao(yc.getNgayTao())
                .ngayXuLy(yc.getNgayXuLy())
                .ghiChuAdmin(yc.getGhiChuAdmin())
                .build();
    }
}
