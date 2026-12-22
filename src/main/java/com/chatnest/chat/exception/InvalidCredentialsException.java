package com.chatnest.chat.exception;


import org.springframework.http.HttpStatus;

public class InvalidCredentialsException extends  ApiException {
    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Tên đăng nhập hoặc mật khẩu không đúng");
    }
}