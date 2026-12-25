package com.chatnest.chat.websocket;

import com.chatnest.chat.config.ChatProperties;
import com.chatnest.chat.dto.ws.WsMessage;
import com.chatnest.chat.exception.NotFoundException;
import com.chatnest.chat.model.Message;
import com.chatnest.chat.service.MessageService;
import com.chatnest.chat.service.RoomService;
import com.chatnest.chat.service.TicketService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.chatnest.chat.service.StickerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    private final RoomService roomService;
    private final SessionRegistry registry;
    private final ChatProperties chatProperties;
    private final TicketService ticketService;
    private final StickerService stickerService; 
    private final MessageService messageService;
    private final ObjectMapper mapper;
    private final com.chatnest.chat.service.FileStorageService fileStorage;

    public ChatWebSocketHandler(SessionRegistry registry, RoomService roomService, ChatProperties chatProperties,
                                TicketService ticketService,StickerService stickerService, MessageService messageService, ObjectMapper mapper,
                                com.chatnest.chat.service.FileStorageService fileStorage) {
        this.fileStorage = fileStorage;
        this.roomService = roomService;
        this.registry = registry;
        this.chatProperties = chatProperties;
        this.ticketService = ticketService;
        this.stickerService = stickerService;
        this.messageService = messageService;
        this.mapper = mapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception{
        Map<String, Object> attributes = session.getAttributes();
        String roomId = (String) attributes.get("roomId");

        //Đổi vé lấy kết nối. Vé dùng rồi thì từ chốiif
        var ticketOpt = ticketService.consumeTicket((String) attributes.get("ticket"), roomId);
        if (ticketOpt.isEmpty()) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        var ticket = ticketOpt.get();
        String userId = ticket.userId();
        String nickname = ticket.nickname();

        attributes.put("userId", userId);
        attributes.put("nickname", nickname);
        attributes.put("joined", true);

        // Gửi an toàn khi nhiều người cùng ghi và ngăt người nhận quá chậm
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(session, 5_000, 64*1024);
        registry.addRoom(roomId, safe);

        log.info("'{}' vào phòng {}", nickname, roomId);
        broadcast(roomId, WsMessage.event("USER_JOINED", nickname, memberList(roomId)));
        log.info("WS CONNECT: session={} userId={} nickname={}", session.getId(), userId, nickname);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if(!Boolean.TRUE.equals(session.getAttributes().get("joined"))){
            return;
        }
        String roomId = (String) session.getAttributes().get("roomId");
        String userId = (String) session.getAttributes().get("userId");
        String nickname = (String) session.getAttributes().get("nickname");

        if(!allowRate(session)){
            sendTo(session, WsMessage.error("Bạn gửi quá nhanh!"));
            return;
        }

        WsMessage in;
        try {
            in = mapper.readValue(message.getPayload(), WsMessage.class);
        } catch (Exception e) {
            sendTo(session, WsMessage.error(e.getMessage()));
            return;
        }
        if(in.type()== null){
            sendTo(session, WsMessage.error("Tin nhắn không đúng định dạng được hỗ trợ"));
            return;
        }

        switch (in.type()){
            case "CHAT_MESSAGE" -> handleMessage(session, roomId, userId, nickname, in.content());
            case "TYPING" -> broadcastExcept(roomId,session.getId(), WsMessage.event("TYPING", nickname, null));
            case "PING" -> sendTo(session, WsMessage.of("PONG"));
            case "STICKER" -> {
                if(!stickerService.isValid(in.stickerId())) {
                    sendTo(session, WsMessage.error("Sticker không hợp lệ"));
                    return;
                }
                broadcast(roomId, WsMessage.sticker(nickname, in.stickerId()));
            }
            case "IMAGE", "FILE" -> handleAttachment(session, roomId, userId, nickname, in.content());
            default -> sendTo(session, WsMessage.error("Loại tin nhắn không hỗ trợ: " + in.type()));
        }
    }

    private void handleMessage(WebSocketSession session, String roomId, String userId, String nickname, String raw) {
        if(raw == null || raw.isBlank()){
            sendTo(session, WsMessage.error("Tin nhắn không được để trống"));
            return;
        }
        String content = raw.strip();
        log.info("WS SAVE: session={} userId={} nickname={} content={}", session.getId(), userId, nickname, content);
        int max = chatProperties.message().maxLength();
        //Đếm theo code point để emoji tính là một ký tự
        if(content.codePointCount(0, content.length()) > max){
            sendTo(session, WsMessage.error("Tin nhắn tối đa "+ max + " ký tự"));
            return;
        }
        
        //sender lấy từ vé, không thấy thông tin từ client
        messageService.save(roomId, userId, nickname, content, "CHAT_MESSAGE");
        broadcast(roomId, WsMessage.chat(nickname, content));
    }

    /** Client đã upload qua HTTP, ở đây chỉ nhận id rồi báo cho cả phòng. */
    private void handleAttachment(WebSocketSession session, String roomId, String userId, String nickname, String fileId) throws Exception {
        // Loại, tên, dung lượng lấy từ database, không tin client; file phải thuộc đúng phòng này
        var found = fileStorage.find(fileId).filter(f -> f.roomId().equals(roomId));
        if (found.isEmpty()) {
            sendTo(session, WsMessage.error("Không tìm thấy file trong phòng này"));
            return;
        }
        var f = found.get();
        String content = mapper.writeValueAsString(Map.of("id", f.id(), "name", f.name(), "size", f.size()));
        messageService.save(roomId, userId, nickname, content, f.kind());
        broadcast(roomId, WsMessage.attachment(f.kind(), nickname, content));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        if(!Boolean.TRUE.equals(session.getAttributes().get("joined"))){
            return;
        }
        String roomId = (String) session.getAttributes().get("roomId");
        String nickname = (String) session.getAttributes().get("nickname");

        registry.removeRoom(roomId, session.getId());
        try{
            roomService.leaveRoom(roomId, nickname);
            broadcast(roomId, WsMessage.event("USER_LEFT", nickname, memberList(roomId)));
        } catch(NotFoundException e){
            log.info("WS đóng: '{}' rời phòng {} ({})", nickname, roomId, status);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable ex) {
        log.debug("Lỗi transport session {}: {}", session.getId(), ex.getMessage());
    }

    private List<String> memberList(String roomId){
        return roomService.getRoom(roomId).memberList();
    }

    private void broadcast(String roomId, WsMessage message){
        broadcastExcept(roomId, null, message);
    }

    private void broadcastExcept(String roomId, String exceptSessionId, WsMessage message){
        String json = toJson(message);
        if(json == null) return;
        for(WebSocketSession s: registry.getSessions(roomId)){
            if(s.getId().equals(exceptSessionId)) continue;
            send(s, json);
        }
     }

     // chuyển chuỗi sang json
    private String toJson(WsMessage message){
        try{
            return mapper.writeValueAsString(message);
        } catch (Exception e) {
            log.error("Lỗi tạo json: " +  e);
            return null;
        }
    }

    private void sendTo(WebSocketSession session, WsMessage message){
        String json = toJson(message);
        if(json == null) return;

        send(session, json);
    }

    private void send(WebSocketSession s, String json) {
        try {
            if (s.isOpen()) {
                s.sendMessage(new TextMessage(json));
            }
        } catch (IOException | RuntimeException e) {
            log.debug("Không gửi được cho session {}: {}", s.getId(), e.getMessage());
        }
    }

    // Giới hạn số tin mỗi giây trong một kết nối (Time limit per second)
    private boolean allowRate(WebSocketSession session) {
        Map<String, Object> a = session.getAttributes();

        //Thời gian hiện tại
        long nowSec = System.currentTimeMillis() / 1000;

        // THời gian bộ đếm đang sử dụng
        Long sec =(Long) a.get("rlSec");
        int count = (a.get("rCount") instanceof Integer c) ? c : 0;
        if(sec == null || sec !=nowSec) {
            a.put("rlSec", nowSec);
            a.put("rCount", 1); // sec != now -> count +1
            return true;
        }
        if(count >= chatProperties.message().rateLimitPerSecond()) {
            return false;
        }

        a.put("rCount", count + 1);
        return true;
    }
}
