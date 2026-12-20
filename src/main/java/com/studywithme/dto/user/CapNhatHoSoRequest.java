package com.studywithme.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CapNhatHoSoRequest {

    @NotBlank(message = "Họ và tên không được để trống")
    @Size(min = 2, max = 50, message = "Họ và tên phải từ 2 đến 50 ký tự")
    private String hoTen;

    @Pattern(regexp = "^$|^[0-9]{10,11}$", message = "Số điện thoại phải gồm 10 đến 11 chữ số")
    @Size(max = 11, message = "Số điện thoại không được vượt quá 11 chữ số")
    private String soDienThoai;

    @Size(max = 500, message = "Đường dẫn ảnh đại diện không hợp lệ")
    private String anhDaiDien;

    // Dành riêng cho Giảng viên / Gia sư
    @Size(max = 255, message = "Tiêu đề chuyên môn không được vượt quá 255 ký tự")
    private String tieuDeChuyenMon;

    private String gioiThieuBanThan;
}

