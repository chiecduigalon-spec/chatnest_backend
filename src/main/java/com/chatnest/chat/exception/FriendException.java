package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

/** Lỗi nghiệp vụ của tính năng kết bạn (không tìm thấy người dùng, đã là bạn, quá nhiều lời mời...). */
public class FriendException extends ApiException {
    public FriendException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }
}

