package com.chatnest.chat.util;

import java.security.SecureRandom;

// tạo mã phòng ngắn đễ đọc và bảo mật
public class IdGenerator {

    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final String USER_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom random = new SecureRandom();

    private IdGenerator() {}


    public static String newRoomId() {
        StringBuilder sb = new StringBuilder(8);
        for(int i = 0; i < 8; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    public static String newUserId() {
        StringBuffer sb = new StringBuffer("UD");
        for(int i = 0; i < 6; i++) {
            sb.append(USER_ALPHABET.charAt(random.nextInt(USER_ALPHABET.length())));
        }
        return sb.toString();
    }
}
