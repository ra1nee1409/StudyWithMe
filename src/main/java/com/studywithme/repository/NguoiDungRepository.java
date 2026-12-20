package com.studywithme.repository;

import com.studywithme.entity.NguoiDung;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NguoiDungRepository extends JpaRepository<NguoiDung, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM NguoiDung u WHERE u.id = :id")
    Optional<NguoiDung> findByIdForUpdate(@Param("id") Long id);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"danhSachVaiTro"})
    Optional<NguoiDung> findByEmail(String email);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"danhSachVaiTro"})
    Optional<NguoiDung> findByEmailIgnoreCase(String email);

    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    Page<NguoiDung> findByHoTenContainingIgnoreCaseOrEmailContainingIgnoreCase(String hoTen, String email, Pageable pageable);
    List<NguoiDung> findTop5ByOrderByNgayTaoDesc();

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"danhSachVaiTro"})
    List<NguoiDung> findAllByOrderByNgayTaoDesc();

    boolean existsByAnhDaiDien(String anhDaiDien);

    boolean existsByAnhDaiDienAndIdNot(String anhDaiDien, Long id);
}
