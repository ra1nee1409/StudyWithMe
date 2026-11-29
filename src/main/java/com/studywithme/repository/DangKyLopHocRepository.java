package com.studywithme.repository;

import com.studywithme.entity.DangKyLopHoc;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface DangKyLopHocRepository extends JpaRepository<DangKyLopHoc, Long> {

    @EntityGraph(attributePaths = {"lopHoc", "lopHoc.giangVien", "lopHoc.giangVien.nguoiDung", "lopHoc.danhMuc"})
    List<DangKyLopHoc> findByHocVienId(Long hocVienId);
    boolean existsByHocVienIdAndLopHocId(Long hocVienId, Long lopHocId);
    List<DangKyLopHoc> findByLopHocId(Long lopHocId);
    long countByLopHocId(Long lopHocId);
    long countByHocVienId(Long hocVienId);
    @EntityGraph(attributePaths = {"hocVien", "lopHoc"})
    List<DangKyLopHoc> findByLopHocGiangVienId(Long giangVienId);
    long countByLopHocGiangVienId(Long giangVienId);

    @Query("SELECT d.lopHoc.giangVien.id, COUNT(d) FROM DangKyLopHoc d GROUP BY d.lopHoc.giangVien.id")
    List<Object[]> countGroupByGiangVienId();

    @Query("SELECT d.lopHoc.id, COUNT(d) FROM DangKyLopHoc d WHERE d.lopHoc.id IN :lopHocIds GROUP BY d.lopHoc.id")
    List<Object[]> countGroupByLopHocIdIn(@Param("lopHocIds") Collection<Long> lopHocIds);
}
