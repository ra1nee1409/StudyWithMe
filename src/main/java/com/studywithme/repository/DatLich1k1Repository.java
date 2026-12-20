package com.studywithme.repository;

import com.studywithme.entity.DatLich1k1;
import com.studywithme.entity.enums.hocvien.TrangThaiDatLich;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DatLich1k1Repository extends JpaRepository<DatLich1k1, Long> {

    @Override
    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    Optional<DatLich1k1> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DatLich1k1 d WHERE d.id = :id")
    Optional<DatLich1k1> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    Optional<DatLich1k1> findByMaDatLich(String maDatLich);

    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    Optional<DatLich1k1> findByOrderCodePayos(Long orderCodePayos);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DatLich1k1 d WHERE d.orderCodePayos = :orderCodePayos")
    Optional<DatLich1k1> findByOrderCodePayosForUpdate(@Param("orderCodePayos") Long orderCodePayos);

    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    List<DatLich1k1> findByHocVienIdOrderByThoiGianBatDauDesc(Long hocVienId);

    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    List<DatLich1k1> findByGiangVienIdOrderByThoiGianBatDauDesc(Long giangVienId);

    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    Page<DatLich1k1> findByGiangVienIdAndTrangThai(Long giangVienId, TrangThaiDatLich trangThai, Pageable pageable);

    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    List<DatLich1k1> findByTrangThaiOrderByThoiGianBatDauDesc(TrangThaiDatLich trangThai);

    long countByGiangVienId(Long giangVienId);

    long countByHocVienId(Long hocVienId);

    long countByHocVienIdAndTrangThai(Long hocVienId, TrangThaiDatLich trangThai);

    long countByTrangThai(TrangThaiDatLich trangThai);

    boolean existsByGiangVienIdAndThoiGianBatDauLessThanAndThoiGianKetThucGreaterThanAndTrangThaiNot(
            Long giangVienId,
            LocalDateTime thoiGianKetThuc,
            LocalDateTime thoiGianBatDau,
            TrangThaiDatLich trangThaiExcluded
    );

    boolean existsByHocVienIdAndThoiGianBatDauLessThanAndThoiGianKetThucGreaterThanAndTrangThaiNot(
            Long hocVienId,
            LocalDateTime thoiGianKetThuc,
            LocalDateTime thoiGianBatDau,
            TrangThaiDatLich trangThaiExcluded
    );

    boolean existsByMonHocId(Long monHocId);

    boolean existsByLichDayGiaSuId(Long lichDayGiaSuId);

    @EntityGraph(attributePaths = {"hocVien", "giangVien", "giangVien.nguoiDung", "monHoc"})
    List<DatLich1k1> findTop5ByOrderByNgayTaoDesc();

    List<DatLich1k1> findTop5ByHocVienIdAndTrangThaiAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
            Long hocVienId, TrangThaiDatLich trangThai);

    List<DatLich1k1> findTop5ByHocVienIdAndTrangThaiInAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
            Long hocVienId, List<TrangThaiDatLich> trangThais);

    List<DatLich1k1> findTop5ByGiangVienIdAndTrangThaiAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
            Long giangVienId, TrangThaiDatLich trangThai);

    List<DatLich1k1> findTop5ByGiangVienIdAndTrangThaiInAndOrderCodePayosIsNotNullOrderByNgayTaoDesc(
            Long giangVienId, List<TrangThaiDatLich> trangThais);

    boolean existsByHocVienIdAndTrangThaiIn(Long hocVienId, java.util.Collection<TrangThaiDatLich> trangThais);

    boolean existsByGiangVienIdAndTrangThaiIn(Long giangVienId, java.util.Collection<TrangThaiDatLich> trangThais);

    long countByGiangVienIdAndTrangThaiIn(Long giangVienId, java.util.Collection<TrangThaiDatLich> trangThais);

    @Query("SELECT COALESCE(SUM(d.hocPhiCaHoc), 0), COALESCE(SUM(d.phiSanKhauTru), 0), COUNT(d) " +
           "FROM DatLich1k1 d WHERE d.trangThai IN :trangThais")
    List<Object[]> sumDoanhThuTheoTrangThaiIn(@Param("trangThais") java.util.Collection<TrangThaiDatLich> trangThais);
}
