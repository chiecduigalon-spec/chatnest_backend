
package com.chatnest.chat.model;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.*;

@Entity
@Table(name = "room_members")
@IdClass(RoomMember.Key.class)
public class RoomMember {

    // Khóa chính kết hợp: roomId + userId
    public static class Key implements Serializable {

        private static final long serialVersionUID = 1L;

        public String roomId;
        public String userId;

        public Key() {}

        public Key(String roomId, String userId) {
            this.roomId = roomId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key)) return false;
            Key key = (Key) o;
            return Objects.equals(roomId, key.roomId)
                    && Objects.equals(userId, key.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(roomId, userId);
        }
    }

    @Id
    @Column(name = "room_id", length = 16)
    private String roomId;

    @Id
    @Column(name = "user_id", length = 8)
    private String userId;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt = Instant.now();

    // Không còn là khóa chính
    @Column(name = "last_read_message_id")
    private String lastReadMessageId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected RoomMember() {}

    public RoomMember(String roomId, String userId) {
        this.roomId = roomId;
        this.userId = userId;
    }

    public String getRoomId() {
        return roomId;
    }

    public String getUserId() {
        return userId;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public String getLastReadMessageId() {
        return lastReadMessageId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
