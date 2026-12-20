package com.studywithme.entity;

import com.studywithme.entity.enums.admin.TrangThaiGiangVien;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ho_so_giang_vien", indexes = {
        @Index(name = "idx_ho_so_gv_trang_thai_duyet", columnList = "trang_thai_duyet")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoSoGiangVien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "danhSachVaiTro", "soDuVi", "email", "soDienThoai"})
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nguoi_dung_id", nullable = false, unique = true)
    private NguoiDung nguoiDung;

    @Column(name = "tieu_de_chuyen_mon", length = 255)
    private String tieuDeChuyenMon;

    @Column(name = "gioi_thieu_ban_than", columnDefinition = "NVARCHAR(MAX)")
    private String gioiThieuBanThan;

    @Column(name = "link_video_day_thu", length = 500)
    private String linkVideoDayThu;

    @Enumerated(EnumType.STRING)
    @Column(name = "trang_thai_duyet", nullable = false, length = 20)
    @Builder.Default
    private TrangThaiGiangVien trangThaiDuyet = TrangThaiGiangVien.CHO_DUYET;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "ly_do_tu_choi", columnDefinition = "NVARCHAR(MAX)")
    private String lyDoTuChoi;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "so_du_vi", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal soDuVi = BigDecimal.ZERO;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "ten_ngan_hang", length = 100)
    private String tenNganHang;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "so_tai_khoan_ngan_hang", length = 50)
    private String soTaiKhoanNganHang;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "ten_chu_tai_khoan", length = 100)
    private String tenChuTaiKhoan;

    @org.hibernate.annotations.BatchSize(size = 20)
    @OneToMany(mappedBy = "giangVien", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ChungChiGiangVien> danhSachChungChi = new ArrayList<>();

    @com.fasterxml.jackson.annotation.JsonIgnore
    @OneToMany(mappedBy = "giangVien", cascade = CascadeType.ALL)
    @Builder.Default
    private List<LichSuViTien> lichSuGiaoDichVi = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "ngay_tao", nullable = false, updatable = false)
    private LocalDateTime ngayTao;

    @UpdateTimestamp
    @Column(name = "ngay_cap_nhat", nullable = false)
    private LocalDateTime ngayCapNhat;

    @Transient
    private BigDecimal giaThapNhat;

    @Transient
    private String lichTrongGanNhat;

    @Transient
    private Integer soLopDangMo;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public NguoiDung getNguoiDung() {
        return nguoiDung;
    }

    public void setNguoiDung(NguoiDung nguoiDung) {
        this.nguoiDung = nguoiDung;
    }

    public String getTieuDeChuyenMon() {
        return tieuDeChuyenMon;
    }

    public void setTieuDeChuyenMon(String tieuDeChuyenMon) {
        this.tieuDeChuyenMon = tieuDeChuyenMon;
    }

    public String getGioiThieuBanThan() {
        return gioiThieuBanThan;
    }

    public void setGioiThieuBanThan(String gioiThieuBanThan) {
        this.gioiThieuBanThan = gioiThieuBanThan;
    }

    public String getLinkVideoDayThu() {
        return linkVideoDayThu;
    }

    public void setLinkVideoDayThu(String linkVideoDayThu) {
        this.linkVideoDayThu = linkVideoDayThu;
    }

    public TrangThaiGiangVien getTrangThaiDuyet() {
        return trangThaiDuyet;
    }

    public void setTrangThaiDuyet(TrangThaiGiangVien trangThaiDuyet) {
        this.trangThaiDuyet = trangThaiDuyet;
    }

    public String getLyDoTuChoi() {
        return lyDoTuChoi;
    }

    public void setLyDoTuChoi(String lyDoTuChoi) {
        this.lyDoTuChoi = lyDoTuChoi;
    }

    public BigDecimal getSoDuVi() {
        return soDuVi;
    }

    public void setSoDuVi(BigDecimal soDuVi) {
        this.soDuVi = soDuVi;
    }

    public String getTenNganHang() {
        return tenNganHang;
    }

    public void setTenNganHang(String tenNganHang) {
        this.tenNganHang = tenNganHang;
    }

    public String getSoTaiKhoanNganHang() {
        return soTaiKhoanNganHang;
    }

    public void setSoTaiKhoanNganHang(String soTaiKhoanNganHang) {
        this.soTaiKhoanNganHang = soTaiKhoanNganHang;
    }

    public String getTenChuTaiKhoan() {
        return tenChuTaiKhoan;
    }

    public void setTenChuTaiKhoan(String tenChuTaiKhoan) {
        this.tenChuTaiKhoan = tenChuTaiKhoan;
    }

    public List<ChungChiGiangVien> getDanhSachChungChi() {
        return danhSachChungChi;
    }

    public void setDanhSachChungChi(List<ChungChiGiangVien> danhSachChungChi) {
        this.danhSachChungChi = danhSachChungChi;
    }

    public List<LichSuViTien> getLichSuGiaoDichVi() {
        return lichSuGiaoDichVi;
    }

    public void setLichSuGiaoDichVi(List<LichSuViTien> lichSuGiaoDichVi) {
        this.lichSuGiaoDichVi = lichSuGiaoDichVi;
    }

    public LocalDateTime getNgayTao() {
        return ngayTao;
    }

    public void setNgayTao(LocalDateTime ngayTao) {
        this.ngayTao = ngayTao;
    }

    public LocalDateTime getNgayCapNhat() {
        return ngayCapNhat;
    }

    public void setNgayCapNhat(LocalDateTime ngayCapNhat) {
        this.ngayCapNhat = ngayCapNhat;
    }
}
