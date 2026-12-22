package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

public class InvalidRoomRequestException extends ApiException {
    public InvalidRoomRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_ROOM_REQUESTS", message);
    }
}
