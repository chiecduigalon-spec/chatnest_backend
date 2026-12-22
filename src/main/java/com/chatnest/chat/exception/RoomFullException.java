package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

public class RoomFullException extends ApiException {
    public RoomFullException(){
        super(HttpStatus.CONFLICT, "ROOM_FULL", "Phòng đã đầy!");
    }
}
