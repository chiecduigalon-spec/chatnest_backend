package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

/** Lỗi trong quá trình xác thực email (sai mã, hết hạn, gửi quá nhiều lần, không gửi được thư...). */
public class VerificationException extends ApiException {
    public VerificationException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }
}

