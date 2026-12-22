package com.chatnest.chat.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record JoinRoomRequest (

    @NotBlank(message = "Nickname không được để trống")
    @Pattern(regexp = "^[\\p{L}\\p{N} _.-]{2,20}$",
        message = "Nickname dài 2-20 ký tự chỉ gồm chữ số và khoảng trăng")

    String nickname,

    @Size(max=64, message = "Mật khẩu quá dài")

    String password // null nếu phòng công khai
){}
