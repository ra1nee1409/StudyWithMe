package com.studywithme.repository;

import com.studywithme.entity.YeuCauRutTien;
import com.studywithme.entity.enums.admin.TrangThaiRutTien;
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
public interface YeuCauRutTienRepository extends JpaRepository<YeuCauRutTien, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT y FROM YeuCauRutTien y WHERE y.id = :id")
    Optional<YeuCauRutTien> findByIdForUpdate(@Param("id") Long id);
    
    @EntityGraph(attributePaths = {"giangVien", "giangVien.nguoiDung"})
    List<YeuCauRutTien> findByGiangVienIdOrderByNgayTaoDesc(Long giangVienId);
    
    @EntityGraph(attributePaths = {"giangVien", "giangVien.nguoiDung"})
    List<YeuCauRutTien> findAllByOrderByNgayTaoDesc();

    @EntityGraph(attributePaths = {"giangVien", "giangVien.nguoiDung"})
    List<YeuCauRutTien> findByTrangThaiOrderByNgayTaoDesc(TrangThaiRutTien trangThai);

    @Override
    @EntityGraph(attributePaths = {"giangVien", "giangVien.nguoiDung"})
    Optional<YeuCauRutTien> findById(Long id);

    @EntityGraph(attributePaths = {"giangVien", "giangVien.nguoiDung"})
    Page<YeuCauRutTien> findByTrangThai(TrangThaiRutTien trangThai, Pageable pageable);
    
    long countByTrangThai(TrangThaiRutTien trangThai);

    @Query("SELECT y.trangThai, COUNT(y), COALESCE(SUM(y.soTienRut), 0) FROM YeuCauRutTien y GROUP BY y.trangThai")
    List<Object[]> thongKeTheoTrangThai();

    boolean existsByGiangVienIdAndTrangThai(Long giangVienId, TrangThaiRutTien trangThai);

    @Query("SELECT COALESCE(SUM(y.soTienRut), 0) FROM YeuCauRutTien y WHERE y.giangVien.id = :gvId AND y.trangThai = :trangThai")
    java.math.BigDecimal sumSoTienByGiangVienIdAndTrangThai(@Param("gvId") Long giangVienId, @Param("trangThai") TrangThaiRutTien trangThai);
}
