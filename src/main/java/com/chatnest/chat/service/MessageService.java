package com.chatnest.chat.service;

import com.chatnest.chat.model.Message;
import com.chatnest.chat.repository.MessageRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {
    private final MessageRepository messageRepo;

    public MessageService(MessageRepository messageRepo) {
        this.messageRepo = messageRepo;
    }

    /** Lưu tin nhắn mới xuống database */
    @Transactional
    public Message save( String roomId, String userId, String nickname, String content, String type) {
        String id = UUID.randomUUID().toString();
        Message msg = new Message(id, roomId, userId, nickname, type, content);
        return messageRepo.save(msg);
    }

    /** Lấy lịch sử tin nhắn của phòng */
    public List<Message> getRecentMessages(String roomId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        List<Message> newestFirst = messageRepo.findByRoomIdOrderByCreatedAtDesc(
                roomId, PageRequest.of(0, safeLimit));
        List<Message> ordered = new ArrayList<>(newestFirst);
        Collections.reverse(ordered);
        return ordered;
    }

    /** Xóa tin nhắn khi dọn phòng trống */
    @Transactional
    public void deleteRoomMessages(String roomId) {
        messageRepo.deleteByRoomId(roomId);
    }
}