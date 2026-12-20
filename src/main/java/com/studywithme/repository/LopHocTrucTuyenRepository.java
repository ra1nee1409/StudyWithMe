package com.studywithme.repository;

import com.studywithme.entity.LopHocTrucTuyen;
import com.studywithme.entity.enums.giaovien.TrangThaiLopHoc;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LopHocTrucTuyenRepository extends JpaRepository<LopHocTrucTuyen, Long> {

    @Override
    @EntityGraph(attributePaths = {"danhMuc", "giangVien", "giangVien.nguoiDung"})
    List<LopHocTrucTuyen> findAll();

    @Override
    @EntityGraph(attributePaths = {"danhMuc", "giangVien", "giangVien.nguoiDung"})
    Page<LopHocTrucTuyen> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"danhMuc"})
    List<LopHocTrucTuyen> findByGiangVienId(Long giangVienId);

    @EntityGraph(attributePaths = {"danhMuc", "danhSachHocVien"})
    List<LopHocTrucTuyen> findByGiangVienIdOrderByNgayTaoDesc(Long giangVienId);

    long countByGiangVienId(Long giangVienId);

    @EntityGraph(attributePaths = {"danhMuc", "giangVien", "giangVien.nguoiDung"})
    Page<LopHocTrucTuyen> findByTrangThai(TrangThaiLopHoc trangThai, Pageable pageable);

    boolean existsByDanhMucId(Long danhMucId);

    long countByDanhMucId(Long danhMucId);

    @EntityGraph(attributePaths = {"danhMuc", "giangVien", "giangVien.nguoiDung"})
    List<LopHocTrucTuyen> findByGiangVienIdAndTrangThaiOrderByNgayTaoDesc(Long giangVienId, TrangThaiLopHoc trangThai);

    @EntityGraph(attributePaths = {"danhMuc", "giangVien", "giangVien.nguoiDung"})
    List<LopHocTrucTuyen> findTop5ByOrderByNgayTaoDesc();

    @Query("SELECT l.giangVien.id, COUNT(l) FROM LopHocTrucTuyen l GROUP BY l.giangVien.id")
    List<Object[]> countGroupByGiangVienId();

    @Query("SELECT l.danhMuc.id, COUNT(l) FROM LopHocTrucTuyen l GROUP BY l.danhMuc.id")
    List<Object[]> countLopHocGroupByDanhMucId();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM LopHocTrucTuyen l WHERE l.id = :id")
    Optional<LopHocTrucTuyen> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT l.id, l.tieuDeLop FROM LopHocTrucTuyen l WHERE l.id IN :ids")
    List<Object[]> findIdAndTieuDeByIdIn(@Param("ids") Collection<Long> ids);

    @Query("SELECT l.giangVien.id, MIN(l.hocPhiMoiHocVien), COUNT(l) FROM LopHocTrucTuyen l " +
           "WHERE l.giangVien.id IN :ids AND l.trangThai = com.studywithme.entity.enums.giaovien.TrangThaiLopHoc.DANG_MO_DANG_KY " +
           "GROUP BY l.giangVien.id")
    List<Object[]> findOpenClassSummaryByGiangVienIdIn(@Param("ids") Collection<Long> ids);
}
