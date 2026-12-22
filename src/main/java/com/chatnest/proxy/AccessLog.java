package com.chatnest.proxy;

import java.time.Instant;

public class AccessLog {
    public static synchronized void write(String ip, String request, int status, long ms) {
        // loai bỏ \r\n chống log injection
        System.out.println(Instant.now() + " " + ip + " \"" + request.replaceAll("[\\r\\n]", "") + "\" "
                + status + " " + ms + "ms");
    }
}