package com.chatnest.proxy;

import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Balancer {
    private final List<Backend> all = new ArrayList<>();
    private final AtomicInteger idx = new AtomicInteger();

    public Balancer(String[] specs) {
        for (String s : specs) {
            String[] p = s.trim().split(":");
            all.add(new Backend(p[0], Integer.parseInt(p[1])));
        }
    }

    /** Round-robin trên các backend đang sống. */
    public Backend next() {
        for (int i = 0; i < all.size(); i++) {
            Backend b = all.get(Math.floorMod(idx.getAndIncrement(), all.size()));
            if (b.up) return b;
        }
        return null;
    }

    public void markDown(Backend b) { b.up = false; }

    /** 18: mỗi 5 giây thử kết nối, tự đánh dấu sống/chết. */
    public void startHealthCheck() {
        ScheduledExecutorService s = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "health"); t.setDaemon(true); return t; });
        s.scheduleWithFixedDelay(() -> {
            for (Backend b : all) {
                try (Socket sock = new Socket()) {
                    sock.connect(new InetSocketAddress(b.host, b.port), 2_000);
                    b.up = true;
                } catch (Exception e) { b.up = false; }
            }
        }, 0, 5, TimeUnit.SECONDS);
    }
}