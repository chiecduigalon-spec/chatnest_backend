package com.chatnest.chat.model;

import java.util.UUID;

public record Principal(String id, String displayName, boolean guest) {

    public static Principal guest(String nickname) {
        return new Principal("g_" + UUID.randomUUID(), nickname, true);
    }

    public static Principal user(long userId, String username) {
        return new Principal("u_" + userId, username, false);
    }
}