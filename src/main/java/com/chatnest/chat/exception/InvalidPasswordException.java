package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

public class InvalidPasswordException extends ApiException{
    public InvalidPasswordException(){
        super(HttpStatus.FORBIDDEN, "INVALID_PASSWORD", "Mật khẩu phòng không đúng!");
    }
}
