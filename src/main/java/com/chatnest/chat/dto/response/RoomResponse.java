package com.chatnest.chat.dto.response;

import java.time.Instant;
import com.chatnest.chat.model.Room;

public record RoomResponse(
        String id,
        String name,
        int maxSize,
        int currentSize,
        boolean hasPassword,
        String ownerNickname,
        Instant createdAt
){
    public static RoomResponse from(Room r) {

        return new RoomResponse(r.getId(), r.getName(), r.getMaxSize(),
                r.memberCount(), r.hasPassword(), r.getOwnerNickname(), r.getCreatedAt());
    }
}
