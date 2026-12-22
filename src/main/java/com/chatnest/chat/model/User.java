package com.chatnest.chat.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users",
        uniqueConstraints = @UniqueConstraint(name = "uq_users_username_lower",
                columnNames = "username_lower"))
public class User {

    @Id
    @Column(name = "id", nullable = false, updatable = false, length = 10)
    private String id;

    @Column(name ="username", nullable = false, length = 20)
    private String username;

    @Column(name = "username_lower", nullable = false, length = 20)
    private String usernameLower;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "password", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected User() {}

    public User(String id, String email, String username, String passwordHash) {
        this.id = id;
        this.username = username;
        this.usernameLower = username.toLowerCase(java.util.Locale.ROOT);
        this.email = email.toLowerCase(java.util.Locale.ROOT);
        this.passwordHash = passwordHash;
        this.createdAt = Instant.now();
    }

    public String getId()        { return id; }
    public String getUsername()     { return username; }
    public String getUsernameLower(){ return usernameLower; }
    public String getEmail()      { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Instant getCreatedAt()   { return createdAt; }
}