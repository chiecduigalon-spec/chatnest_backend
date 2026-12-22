package com.chatnest.chat.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.chatnest.chat.model.Message;

public interface MessageRepository extends JpaRepository<Message, String> {
    // Lấy limit tin nhắn mới nhất của phòng 
    List<Message> findByRoomIdOrderByCreatedAtDesc(String roomId, Pageable pageable);

    // xóa toàn bộ tin nhắn khi dọn phòng
    void deleteByRoomId(String roomId);
}