package com.studywithme.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoiMatKhauRequest {

    @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại")
    @Size(max = 32, message = "Mật khẩu hiện tại không được vượt quá 32 ký tự")
    private String matKhauHienTai;

    @NotBlank(message = "Vui lòng nhập mật khẩu mới")
    @Size(min = 6, max = 32, message = "Mật khẩu mới phải từ 6 đến 32 ký tự")
    private String matKhauMoi;

    @NotBlank(message = "Vui lòng xác nhận lại mật khẩu mới")
    @Size(min = 6, max = 32, message = "Xác nhận mật khẩu mới phải từ 6 đến 32 ký tự")
    private String xacNhanMatKhau;
}

