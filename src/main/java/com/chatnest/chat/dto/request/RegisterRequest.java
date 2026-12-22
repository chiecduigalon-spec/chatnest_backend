package com.chatnest.chat.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Email không được để trống")
        @Email @Size(max = 255)
        String email,

        @NotBlank(message = "Tên đăng nhập không được để trống")
        @Pattern(regexp = "^[A-Za-z0-9_.-]{3,20}$",
                message = "Tên đăng nhập dài 3-12 ký tự, chỉ gồm chữ không dấu, số, một số ký tự đặc biệt")
        String username,

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 8, max = 50, message = "Mật khẩu dài 8-50 ký tự")
        String password
) {}
