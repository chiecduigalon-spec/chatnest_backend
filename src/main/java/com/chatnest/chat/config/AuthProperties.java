package com.chatnest.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

@ConfigurationProperties(prefix = "chatnest.auth")
public record AuthProperties(String jwtSecret, int tokenTtlMinutes, int maxFailedAttempts, int lockMinutes) {
    public AuthProperties {
        if(jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("jwtSecret phải dài tối thiểu 32 bytes");
        }
        if(tokenTtlMinutes <= 0 || maxFailedAttempts <= 0 || lockMinutes <= 0) {
            throw new IllegalArgumentException("Cấu hình chatnest phải là số dương");
        }
    }
}