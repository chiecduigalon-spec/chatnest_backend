package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

public class TooManyRoomsException extends ApiException {
    public TooManyRoomsException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS", message);
    }
}
