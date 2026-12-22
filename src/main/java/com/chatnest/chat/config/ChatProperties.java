package com.chatnest.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;


@ConfigurationProperties(prefix = "chatnest")
public record ChatProperties(
        Room room,
        Message message,
        WebSocket websocket
) {

    public record Room(
            int maxSizeDefault,int maxSizeLimit, int maxNameLength, int emptyRoomTtlMinutes
    ) {
        public Room {
            if (emptyRoomTtlMinutes <= 0) {
                throw new IllegalArgumentException(
                        "chatnest.room.empty-room-ttl-minutes phải > 0, hiện là " + emptyRoomTtlMinutes);
            }
        }
    }

    public record Message(
            int maxLength,
            int historySize,
            int rateLimitPerSecond
    ) {}

    public record WebSocket(String path, int maxTextMessageSize,
                            int idleTimeoutSeconds, String[] allowedOrigins) {}
}
