package com.chatnest.proxy;

import java.util.Map;
import java.util.concurrent.*;

public class RateLimiter {
    private static class Bucket { double tokens; long last; }

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final double rate;
    private final double burst;
    private final long idleNanos;   // 10 phút, dài hơn thời gian nạp đầy (bust/rate =2s)
    private final ScheduledExecutorService cleaner;

    public RateLimiter(double perSecond, double burst) {
        this(perSecond, burst, TimeUnit.MINUTES.toNanos(10));
    }

    public RateLimiter(double perSecond, double burst, long idleNanos) {
        this.rate = perSecond;
        this.burst = burst;
        this.idleNanos = idleNanos;
        this.cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ratelimiter-cleaner");
            t.setDaemon(true);                       // không giữ JVM sống khi tắt proxy; luồng dọn không chặn việc tắt proxy
            return t;
        });
        cleaner.scheduleWithFixedDelay(this::cleanup, 1, 1, TimeUnit.MINUTES);
    }

    public boolean allow(String ip) {
        long now = System.nanoTime(); // không bị ảnh hưởng khi đồng hồ hệ thống chỉnh
        Bucket b = buckets.computeIfAbsent(ip, k -> {
            Bucket x = new Bucket();
            x.tokens = burst;
            x.last = now;
            return x;
        });
        synchronized (b) {
            b.tokens = Math.min(burst, b.tokens + (now - b.last) / 1e9 * rate);
            b.last = now;
            if (b.tokens >= 1) { b.tokens -= 1; return true; }
            return false;
        }
    }

    /** Xóa bucket không hoạt động quá idleNanos. */
    void cleanup() {
        long now = System.nanoTime();
        buckets.entrySet().removeIf(e -> {
            Bucket b = e.getValue();
            synchronized (b) {
                return now - b.last > idleNanos;
            }
        });
    }

    public int size() { return buckets.size(); }

    public void shutdown() { cleaner.shutdownNow(); }
}