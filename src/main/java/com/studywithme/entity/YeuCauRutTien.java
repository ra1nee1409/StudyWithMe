package com.studywithme.entity;

import com.studywithme.entity.enums.admin.TrangThaiRutTien;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "yeu_cau_rut_tien", indexes = {
    @Index(name = "idx_yeu_cau_rut_tien_giang_vien", columnList = "giang_vien_id"),
    @Index(name = "idx_yeu_cau_rut_tien_trang_thai", columnList = "trang_thai")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class YeuCauRutTien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "giang_vien_id", nullable = false)
    private HoSoGiangVien giangVien;

    @Column(name = "so_tien_rut", nullable = false, precision = 15, scale = 2)
    private BigDecimal soTienRut;

    @Column(name = "ten_ngan_hang", nullable = false, length = 100)
    private String tenNganHang;

    @Column(name = "so_tai_khoan", nullable = false, length = 50)
    private String soTaiKhoan;

    @Column(name = "ten_chu_tai_khoan", nullable = false, length = 100)
    private String tenChuTaiKhoan;

    @Enumerated(EnumType.STRING)
    @Column(name = "trang_thai", nullable = false, length = 30)
    @Builder.Default
    private TrangThaiRutTien trangThai = TrangThaiRutTien.CHO_XU_LY;

    @Column(name = "ghi_chu_admin", columnDefinition = "NVARCHAR(MAX)")
    private String ghiChuAdmin;

    @CreationTimestamp
    @Column(name = "ngay_tao", nullable = false, updatable = false)
    private LocalDateTime ngayTao;

    @Column(name = "ngay_xu_ly")
    private LocalDateTime ngayXuLy;
}
