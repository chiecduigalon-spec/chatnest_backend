package com.chatnest.chat.exception;

import org.springframework.http.HttpStatus;

public class NicknameTakenException extends ApiException {
    public NicknameTakenException(String nickname){
        super(HttpStatus.CONFLICT, "NICKNAME_TAKEN", "Nickname " + nickname + " đã có người dùng trong phòng!");
    }
}
