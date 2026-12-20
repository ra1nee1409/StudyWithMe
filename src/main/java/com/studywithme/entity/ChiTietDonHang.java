package com.studywithme.entity;

import com.studywithme.entity.enums.shared.LoaiSanPhamDonHang;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "chi_tiet_don_hang", indexes = {
    @Index(name = "idx_chi_tiet_don_hang_don_hang", columnList = "don_hang_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChiTietDonHang {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "don_hang_id", nullable = false)
    private DonHang donHang;

    @Enumerated(EnumType.STRING)
    @Column(name = "loai_san_pham", nullable = false, length = 30)
    private LoaiSanPhamDonHang loaiSanPham;

    @Column(name = "san_pham_id", nullable = false)
    private Long sanPhamId;

    @Column(name = "don_gia", nullable = false, precision = 15, scale = 2)
    private BigDecimal donGia;

    @Transient
    private String tenSanPham;

    public String getTenSanPham() {
        if (tenSanPham != null && !tenSanPham.isBlank()) {
            return tenSanPham;
        }
        return loaiSanPham == LoaiSanPhamDonHang.KHOA_HOC_VIDEO ? "Khóa học trực tuyến" : "Lớp học gia sư trực tuyến";
    }
}
