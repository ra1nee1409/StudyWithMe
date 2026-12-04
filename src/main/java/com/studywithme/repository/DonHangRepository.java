package com.studywithme.repository;

import com.studywithme.entity.DonHang;
import com.studywithme.entity.enums.shared.TrangThaiThanhToan;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DonHangRepository extends JpaRepository<DonHang, Long> {

        @EntityGraph(attributePaths = { "danhSachChiTiet", "nguoiDung" })
        Optional<DonHang> findByMaDonHang(String maDonHang);

        @EntityGraph(attributePaths = { "danhSachChiTiet", "nguoiDung" })
        Optional<DonHang> findByOrderCodePayos(Long orderCodePayos);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT d FROM DonHang d WHERE d.orderCodePayos = :orderCodePayos")
        Optional<DonHang> findByOrderCodePayosForUpdate(@Param("orderCodePayos") Long orderCodePayos);

        @EntityGraph(attributePaths = { "danhSachChiTiet" })
        List<DonHang> findByNguoiDungIdOrderByNgayTaoDonDesc(Long nguoiDungId);

        List<DonHang> findTop5ByNguoiDungIdAndTrangThaiThanhToanAndOrderCodePayosIsNotNullOrderByNgayTaoDonDesc(
                        Long nguoiDungId, TrangThaiThanhToan trangThaiThanhToan);

        @EntityGraph(attributePaths = { "danhSachChiTiet", "nguoiDung" })
        List<DonHang> findAllByOrderByNgayTaoDonDesc();

        @EntityGraph(attributePaths = { "nguoiDung" })
        Page<DonHang> findByTrangThaiThanhToan(TrangThaiThanhToan trangThaiThanhToan, Pageable pageable);

        @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(d.tongTienThanhToan), 0) FROM DonHang d WHERE d.trangThaiThanhToan = :trangThai")
        java.math.BigDecimal sumTongDoanhThu(
                        @org.springframework.data.repository.query.Param("trangThai") TrangThaiThanhToan trangThai);

        @Query("SELECT COALESCE(SUM(d.tongTienThanhToan), 0) FROM DonHang d WHERE d.trangThaiThanhToan = :trangThai AND d.ngayTaoDon >= :startDate AND d.ngayTaoDon < :endDate")
        java.math.BigDecimal sumDoanhThuKhoangThoiGian(@Param("trangThai") TrangThaiThanhToan trangThai,
                        @Param("startDate") java.time.LocalDateTime startDate,
                        @Param("endDate") java.time.LocalDateTime endDate);

    long countByTrangThaiThanhToan(TrangThaiThanhToan trangThaiThanhToan);

    @Query("SELECT MONTH(d.ngayTaoDon), COALESCE(SUM(d.tongTienThanhToan), 0) FROM DonHang d " +
           "WHERE d.trangThaiThanhToan = :trangThai AND d.ngayTaoDon >= :startDate AND d.ngayTaoDon < :endDate " +
           "GROUP BY MONTH(d.ngayTaoDon)")
    List<Object[]> sumDoanhThuTheoThang(@Param("trangThai") TrangThaiThanhToan trangThai,
                                        @Param("startDate") java.time.LocalDateTime startDate,
                                        @Param("endDate") java.time.LocalDateTime endDate);
}
