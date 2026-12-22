package com.chatnest.chat.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Vui lòng nhập tên đăng nhập hoặc email") @Size(max = 255) String identifier,
        @NotBlank(message = "Mật khẩu không được để trống") @Size(max=50) String password
) {
}
