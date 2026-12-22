package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

public class TooManyAttemptsException extends ApiException {
    public TooManyAttemptsException() {
        super(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS", "Đăng nhập sai quá nhiều lần, vui lòng thử lại sau ít phút");
    }
}
