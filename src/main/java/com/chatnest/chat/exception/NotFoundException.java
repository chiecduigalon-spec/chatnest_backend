package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

public class NotFoundException extends ApiException{
    public NotFoundException(String roomId) {
        super(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND", "Không tìm thấy phòng: " + roomId);
    }
}