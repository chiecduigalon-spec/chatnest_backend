package com.chatnest.chat.model;

import java.time.Instant;
import jakarta.persistence.*;


@Entity @Table(name = "room_members") 
public class RoomMember {
    public record Key(String roomId, String userId, String lastReadMessageId) implements java.io.Serializable {}

    @Id @Column(name = "room_id", length = 16) private String roomId;
    @Id @Column(name = "user_id", length = 8) private String userId;
    @Column(name = "joined_at", nullable = false) private Instant joinedAt = Instant.now();
    @Id @Column(name = "last_read_message_id") private String lastReadMessageId;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();

    protected RoomMember() {}
    public RoomMember(String roomId, String userId) { this.roomId = roomId; this.userId = userId; }
    public String getRoomId() { return roomId; }
    public String getUserId() { return userId; }
    public Instant getJoinedAt() { return joinedAt; }
    public String getLastReadMessageId() { return lastReadMessageId; }
    public Instant getCreatedAt() { return createdAt; }
}