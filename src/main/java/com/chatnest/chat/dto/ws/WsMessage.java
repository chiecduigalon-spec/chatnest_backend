package com.chatnest.chat.dto.ws;

import java.time.Instant;
import java.util.List;

/** Dùng cho tin nhận và tin gửi đi**/
public record WsMessage(
        String type, // gồm chat_message, typing, ping, pong, user_left,...
        String sender,
        String content,
        List<String> users,
        Instant timestamp,
        String stickerId
) {
    /**Nhắn tin thường**/
    public static WsMessage chat(String sender, String content) {
        return new WsMessage("CHAT_MESSAGE", sender, content, null, Instant.now(), null);
    }

    public static WsMessage attachment(String kind, String sender, String content) {
        return new WsMessage(kind, sender, content, null, Instant.now(), null);
    }

     public static WsMessage sticker(String sender, String stickerId) {
        return new WsMessage("STICKER", sender, null, null, Instant.now(), stickerId);
    }

    /**Sự kiện trong phòng: có người vào (afterConnectionEstablished); có người rời phòng afterConnectionCLosed) và có người đang gõ (Typing, gửi cho mn trừ người gõ)**/
    public static WsMessage event(String type, String sender, List<String> users) {
        return new WsMessage(type, sender, null, users, Instant.now(), null);
    }

    /**Báo lỗi cho một người gây lỗi không broadcast: dùng khi tin rỗng; quá dài; sai json; thiếu type, tin không hỗ trợ; rate limit**/
    public static WsMessage error(String message){
        return new WsMessage("ERROR", null, message, null, Instant.now(), null);
    }

    /** Tin chỉ có loại: pong để trả lời ping của client -> giữ kết nối sống **/
    public static WsMessage of(String type){
        return new WsMessage(type, null, null, null, Instant.now(), null);
    }
}
