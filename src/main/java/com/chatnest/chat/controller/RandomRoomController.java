package com.chatnest.chat.controller;

import com.chatnest.chat.exception.NotFoundException;
import com.chatnest.chat.model.Room;
import com.chatnest.chat.service.RoomService;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
// @CrossOrigin
public class RandomRoomController {

    private final RoomService roomService;

    public RandomRoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping("/api/rooms/random")
    public Map<String, Object> random() {
        List<Room> available = roomService.listRoom().stream()
                .filter(r -> !r.hasPassword())                 // phòng công khai
                .filter(r -> r.memberCount() < r.getMaxSize()) // còn chỗ
                .toList();

        if (available.isEmpty()) {
            throw new NotFoundException("Hiện chưa có phòng trống, hãy tạo phòng mới");
        }

        Room chosen = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        return Map.of(
                "roomId", chosen.getId(),
                "name", chosen.getName(),
                "memberCount", chosen.memberCount(),
                "maxSize", chosen.getMaxSize());
    }
}