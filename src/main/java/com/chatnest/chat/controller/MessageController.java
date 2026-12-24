package com.chatnest.chat.controller;

import com.chatnest.chat.model.Message;
import com.chatnest.chat.service.MessageService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MessageController {

    private final MessageService service;

    public MessageController(MessageService service) {
        this.service = service;
    }

    /** Lịch sử tin nhắn của phòng, cũ -> mới. Tối đa 200 tin mỗi lần. */
    @GetMapping("/api/rooms/{roomId}/messages")
    public List<Message> history(@PathVariable String roomId,
                                 @RequestParam(defaultValue = "50") int limit) {
        return service.getRecentMessages(roomId, limit);
    }
}
