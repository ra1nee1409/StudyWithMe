package com.studywithme.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "chuong_hoc", indexes = {
    @Index(name = "idx_chuong_hoc_khoa_hoc", columnList = "khoa_hoc_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChuongHoc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "khoa_hoc_id", nullable = false)
    private KhoaHoc khoaHoc;

    @Column(name = "tieu_de_chuong", nullable = false, length = 255)
    private String tieuDeChuong;

    @Column(name = "thu_tu_sap_xep", nullable = false)
    @Builder.Default
    private Integer thuTuSapXep = 1;

    @OneToMany(mappedBy = "chuongHoc", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("thuTuSapXep ASC")
    @BatchSize(size = 20)
    @Builder.Default
    private List<BaiHoc> danhSachBaiHoc = new ArrayList<>();

    // Alias helper for templates
    public String getTenChuong() {
        return this.tieuDeChuong;
    }
}
