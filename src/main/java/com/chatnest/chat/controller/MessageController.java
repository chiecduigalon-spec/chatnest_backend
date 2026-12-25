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

    private final com.chatnest.chat.service.RoomService roomService;
    private final com.chatnest.chat.security.PrincipalResolver principalResolver;

    public MessageController(MessageService service,
                             com.chatnest.chat.service.RoomService roomService,
                             com.chatnest.chat.security.PrincipalResolver principalResolver) {
        this.service = service;
        this.roomService = roomService;
        this.principalResolver = principalResolver;
    }

    /** Lịch sử tin nhắn của phòng, cũ -> mới. Tối đa 200 tin mỗi lần. */
    @GetMapping("/api/rooms/{roomId}/messages")
    public List<Message> history(@PathVariable String roomId,
                                 @RequestParam(defaultValue = "50") int limit,
                                 jakarta.servlet.http.HttpServletRequest http) {
        // Chỉ người đang ở trong phòng mới đọc được lịch sử
        String userId = principalResolver.require(http).id().substring(2);
        if (!roomService.getRoom(roomId).hasUser(userId)) {
            throw new com.chatnest.chat.exception.ApiException(org.springframework.http.HttpStatus.FORBIDDEN,
                    "FORBIDDEN", "Bạn chưa tham gia phòng này");
        }
        return service.getRecentMessages(roomId, limit);
    }
}
