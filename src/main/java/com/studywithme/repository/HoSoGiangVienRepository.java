package com.studywithme.repository;

import com.studywithme.entity.HoSoGiangVien;
import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import com.studywithme.entity.enums.giaovien.LoaiChungChi;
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
public interface HoSoGiangVienRepository extends JpaRepository<HoSoGiangVien, Long> {

    @EntityGraph(attributePaths = {"nguoiDung"})
    Optional<HoSoGiangVien> findByNguoiDungId(Long nguoiDungId);

    @EntityGraph(attributePaths = {"nguoiDung"})
    Optional<HoSoGiangVien> findByNguoiDungEmail(String email);

    @EntityGraph(attributePaths = {"nguoiDung"})
    Page<HoSoGiangVien> findByTrangThaiDuyet(TrangThaiGiangVien trangThaiDuyet, Pageable pageable);

    long countByTrangThaiDuyet(TrangThaiGiangVien trangThaiDuyet);

    @EntityGraph(attributePaths = {"nguoiDung", "danhSachChungChi"})
    List<HoSoGiangVien> findByTrangThaiDuyetOrderByNgayTaoDesc(TrangThaiGiangVien trangThaiDuyet);

    @EntityGraph(attributePaths = {"nguoiDung", "danhSachChungChi"})
    List<HoSoGiangVien> findTop4ByTrangThaiDuyetOrderByNgayTaoDesc(TrangThaiGiangVien trangThaiDuyet);

    @EntityGraph(attributePaths = {"nguoiDung"})
    List<HoSoGiangVien> findTop5ByOrderByNgayTaoDesc();

    @EntityGraph(attributePaths = {"nguoiDung"})
    List<HoSoGiangVien> findAllByOrderByNgayTaoDesc();

    @EntityGraph(attributePaths = {"nguoiDung"})
    List<HoSoGiangVien> findAllWithUserByIdIn(java.util.Collection<Long> ids);

    @Override
    @EntityGraph(attributePaths = {"nguoiDung", "danhSachChungChi"})
    Optional<HoSoGiangVien> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM HoSoGiangVien h WHERE h.id = :id")
    Optional<HoSoGiangVien> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"nguoiDung"})
    @Query("SELECT h FROM HoSoGiangVien h " +
           "WHERE h.trangThaiDuyet = :trangThai " +
           "AND (:keyword IS NULL OR LOWER(h.nguoiDung.hoTen) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(h.tieuDeChuyenMon) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(h.gioiThieuBanThan) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:loaiChungChi IS NULL OR EXISTS (SELECT 1 FROM ChungChiGiangVien c WHERE c.giangVien = h AND c.loaiChungChi = :loaiChungChi))")
    Page<HoSoGiangVien> locGiaSu(@Param("trangThai") TrangThaiGiangVien trangThai,
                                 @Param("keyword") String keyword,
                                 @Param("loaiChungChi") LoaiChungChi loaiChungChi,
                                 Pageable pageable);

    @EntityGraph(attributePaths = {"nguoiDung", "danhSachChungChi"})
    List<HoSoGiangVien> findTop4ByTrangThaiDuyetAndIdNotOrderByNgayTaoDesc(TrangThaiGiangVien trangThaiDuyet, Long id);

    @Query("SELECT COALESCE(SUM(h.soDuVi), 0) FROM HoSoGiangVien h")
    java.math.BigDecimal sumTongSoDuVi();
}
