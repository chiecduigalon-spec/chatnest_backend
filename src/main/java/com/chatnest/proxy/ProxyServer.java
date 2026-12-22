package com.chatnest.proxy;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProxyServer{
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PROXY_PORT", "80"));
        String[] backends = System.getenv()
                .getOrDefault("BACKENDS", "localhost:8080").split(",");

        Balancer balancer = new Balancer(backends);
        balancer.startHealthCheck();                       // 18
        RateLimiter limiter = new RateLimiter(20, 40);     // 17: 20 req/s, burst 40

        ExecutorService pool = Executors.newCachedThreadPool();
        // Java 17: Executors.newFixedThreadPool(200)

        try (ServerSocket server = new ServerSocket(port)) {
            System.out.println("Proxy chạy cổng " + port + " -> " + String.join(",", backends));
            while (true) {
                Socket client = server.accept();           // 11: nhận kết nối TCP
                pool.submit(new ConnectionHandler(client, balancer, limiter));
            }
        }
    }
}