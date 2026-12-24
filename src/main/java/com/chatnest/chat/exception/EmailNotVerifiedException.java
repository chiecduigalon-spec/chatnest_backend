package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

/** Tài khoản chưa xác thực email nên chưa được đăng nhập / dùng token. */
public class EmailNotVerifiedException extends ApiException {
    public EmailNotVerifiedException(String message) {
        super(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", message);
    }
}
