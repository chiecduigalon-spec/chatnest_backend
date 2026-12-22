package com.chatnest.chat.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateRoomRequest(

    @NotBlank(message = "Tên phòng không được để trống!")
    @Size(max = 100, message="Tên phòng quá dài")
    // chặn ký tự điều khiển và thẻ HTML trong đó ^ và $ là bắt đầu và kết thúc chuỗi;
    // [...] cho phép ký t nằm trong danh sách

    @Pattern(regexp = "^[^<>\\p{Cntrl}]+$",
            message = "Tên phòng chứa ký tự không hợp lệ")
    String name,

    @NotBlank(message = "Nickname không được để trống!")
    @Pattern(regexp = "^[\\p{L}\\p{N} _.-]{2,20}$",
            message = "Nickname dài 2-20 ký tự, chỉ gồm chữ, số, khoảng trắng, _ . -")
    String nickname,

    @Min(value = 2, message="Phòng cần tối thiểu 2 người")
    @Max(value=10, message="Phòng chứa tối đa 10 người")
    Integer maxSize,

    @Size(min=6, max=20, message="Mật khẩu dài 6-20 ký tự")
    String password
){}