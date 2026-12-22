package com.chatnest.chat.model;

import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "messages")
public class Message {
    @Id
    @Column(name = "id", nullable = false, updatable = false, length = 36)
    private String id;

    @Column(name = "room_id", nullable = false, length = 16)
    private String roomId;

    @Column(name = "user_id", nullable = false, length = 20)
    private String userId;

    @Column(name = "nickname", length=20)
    private String nickname;

    @Column(name = "type", nullable = false, length = 20)
    private String type;   

    @Column(name = "content", nullable = false, length = 2000)   
    private String content;

    @Column(name ="sticker_id", length = 50)
    private String stickerId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Message() {}

    public Message(String id, String roomId, String userId, String nickname, String type, String content) {
        this.id = id;
        this.roomId = roomId;
        this.userId = userId;
        this.nickname = nickname;
        this.type = type;
        this.content = content;
    }

    public String getId() { return id; }
    public String getRoomId() { return roomId; }
    public String getSender() { return userId; }
    public String getNickname() {return nickname;}
    public String getType() { return type; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }

    public void setRoomId(String roomId) { this.roomId = roomId; }
    public void setSender(String sender) { this.userId = sender; }
    public void setNickname(String nickname) {this.nickname = nickname;}
    public void setType(String type) { this.type = type; }
    public void setContent(String content) { this.content = content; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}