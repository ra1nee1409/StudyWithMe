package com.studywithme.dto.chat;

import com.studywithme.entity.enums.shared.LoaiTinNhan;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuiTinNhanRequest {

    @NotNull(message = "Người nhận không được để trống")
    private Long nguoiNhanId;

    @Size(max = 5000, message = "Nội dung tin nhắn không được vượt quá 5000 ký tự")
    private String noiDung;

    @Builder.Default
    private LoaiTinNhan loaiTinNhan = LoaiTinNhan.VAN_BAN;

    private Map<String, Object> duLieuDinhKem;
}
