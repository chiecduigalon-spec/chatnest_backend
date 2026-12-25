package com.chatnest.chat.model;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.persistence.*;

@Entity @Table(name = "rooms")

public class Room {
    @Id @Column(length = 16) private String id;
    @Column(nullable = false, length = 100) private String name;
    @Column(name = "password", length = 100) private String passwordHash;
    @Column(name = "max_limit", nullable = false) private int maxSize;
    @Column(name = "status", nullable = false) private String status;
    @Column(name = "ownerNickname", nullable = false) private String ownerNickname;
    @Column(name = "creatorId", nullable = false) private String creatorId;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();
    @Column(name = "last_activity_at", nullable = false) private Instant lastActiveAt = Instant.now();

    @Transient
    private final Set<String> members= ConcurrentHashMap.newKeySet();

    /** nickname (chữ thường) -> id tài khoản đã vào phòng bằng nickname đó */
    @Transient
    private final java.util.Map<String, String> owners = new ConcurrentHashMap<>();
    public void setOwner(String nickname, String userId) { owners.put(nickname.toLowerCase(java.util.Locale.ROOT), userId); }
    public boolean isOwner(String nickname, String userId) { return userId.equals(owners.get(nickname.toLowerCase(java.util.Locale.ROOT))); }
    public boolean hasUser(String userId) { return owners.containsValue(userId); }

    @Transient
    private volatile boolean matchmaking;     // true = phòng ghép ngẫu nhiên
    public boolean isMatchmaking() { return matchmaking; }
    public void setMatchmaking(boolean v) { this.matchmaking = v; }

    protected Room() {}
    public Room(String id, String name, String passwordHash, int maxSize, String status, String ownerNickname, String creatorId) {
        this.id = id; 
        this.name = name; 
        this.passwordHash = passwordHash; 
        this.maxSize = maxSize;
        this.status = status; 
        this.ownerNickname = ownerNickname;
        this.passwordHash = passwordHash; 
        this.creatorId = creatorId;
    }

    public boolean hasPassword() {return passwordHash!=null;}
    public int memberCount() {return members.size();}
    public boolean isEmpty() {return members.isEmpty();}
    public void touch() {this.lastActiveAt = Instant.now();}

    public String getId() { return id; }
    public String getName() { return name; }
    public String getStatus() { return status; }
    public String getCreatorId() { return creatorId; }
    public String getOwnerNickname() { return ownerNickname; }
    public int getMaxSize() { return maxSize; }
    public String getPasswordHash() { return passwordHash; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastActiveAt() { return lastActiveAt; }
    public Set<String> getMembers() {return members;}

    /** thêm thành viên: kiểm tra trung tên và sức chứa nếu thỏa mãn hay không**/
    public enum JoinStatus {OK, FULL, NICKNAME_TAKEN}

    public synchronized JoinStatus tryJoin(String nickname) {
        boolean taken = members.stream().anyMatch(m -> m.equalsIgnoreCase(nickname));

        if(taken) {
            return JoinStatus.NICKNAME_TAKEN;
        }
        if(members.size() >= maxSize) {
            return JoinStatus.FULL;
        }
        members.add(nickname);
        touch();
        return JoinStatus.OK;
    }

    public synchronized boolean leave(String nickname) {
        boolean removed= members.removeIf(m-> m.equalsIgnoreCase(nickname));
        if(removed) {
            owners.remove(nickname.toLowerCase(java.util.Locale.ROOT));
            touch();
        }
        return removed;
    }

    public synchronized java.util.List<String> memberList()
    {
        return java.util.List.copyOf(members);
    }
}