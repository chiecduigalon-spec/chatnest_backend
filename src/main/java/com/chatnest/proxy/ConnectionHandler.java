package com.chatnest.proxy;

import java.io.*;
import java.net.*;

public class ConnectionHandler implements Runnable {
    private final Socket client;
    private final Balancer balancer;
    private final RateLimiter limiter;

    public ConnectionHandler(Socket c, Balancer b, RateLimiter l) { client = c; balancer = b; limiter = l; }

    @Override public void run() {
        long start = System.currentTimeMillis();
        String ip = client.getInetAddress().getHostAddress();
        String reqLine = "-"; int status = 0;
        try (client) {
            client.setSoTimeout(15_000);                            // 16: timeout đọc request
            InputStream cin = client.getInputStream();
            OutputStream cout = client.getOutputStream();

            HttpRequest req;
            try {
                req = HttpRequest.parse(cin);
            } catch (PayloadTooLarge e) {
                status = 413; respond(cout, 413, "Payload Too Large");
                client.shutdownOutput();
                byte[] skip = new byte[8192];                       // đọc bỏ tối đa ~20MB để client kịp nhận 413
                for (int i = 0, n = 0; i < 20 * 1024 * 1024 && (n = cin.read(skip)) != -1; i += n) { }
                return;
            }
            if (req == null) return;
            reqLine = req.method + " " + req.path;
            boolean trustedPeer = isInternal(client.getInetAddress());
            if (trustedPeer) ip = realIp(req, ip);                  // đứng sau load balancer của Render
            String proto = trustedPeer && "https".equalsIgnoreCase(req.headers.get("x-forwarded-proto")) ? "https" : "http";

            if (!limiter.allow(ip)) {                               // 17
                status = 429; respond(cout, 429, "Too Many Requests"); return;
            }
            Backend be = balancer.next();                           // 16: cân bằng tải
            if (be == null) { status = 503; respond(cout, 503, "Backend unavailable"); return; }

            try (Socket upstream = new Socket()) {
                upstream.connect(new InetSocketAddress(be.host, be.port), 5_000);
                upstream.setSoTimeout(30_000);
                OutputStream uout = upstream.getOutputStream();
                writeRequest(uout, req, ip, proto);                 // 12: chuyển tiếp

                if (req.isWebSocketUpgrade()) {                     // 14
                    status = 101;
                    client.setSoTimeout(0); upstream.setSoTimeout(0);
                    tunnel(client, upstream);
                } else {
                    status = pipeResponse(upstream.getInputStream(), cout);
                }
            } catch (IOException e) {
                balancer.markDown(be);
                status = 502; respond(cout, 502, "Bad Gateway");
            }
        } catch (IOException ignored) {
        } finally {
            AccessLog.write(ip, reqLine, status, System.currentTimeMillis() - start);   // 15
        }
    }

    /** Kết nối đến từ mạng nội bộ (load balancer) thì mới tin các header do nó gắn. */
    private static boolean isInternal(java.net.InetAddress a) {
        return a.isLoopbackAddress() || a.isSiteLocalAddress();
    }

    /** IP thật của người dùng: Render đi qua Cloudflare, header CF-Connecting-IP do Cloudflare gắn. */
    private static String realIp(HttpRequest r, String fallback) {
        String cf = r.headers.get("cf-connecting-ip");
        return cf != null && cf.matches("[0-9a-fA-F:.]{2,45}") ? cf : fallback;
    }

    /** Ghi request sang backend. GHI ĐÈ X-Forwarded-For / Proto bằng giá trị proxy đã kiểm tra. */
    private void writeRequest(OutputStream out, HttpRequest r, String clientIp, String proto) throws IOException {
        StringBuilder sb = new StringBuilder(r.method + " " + r.path + " " + r.version + "\r\n");
        for (var e : r.headers.entrySet()) {
            String k = e.getKey();
            if (k.equals("x-forwarded-for") || k.equals("x-forwarded-proto") || k.equals("connection") && !r.isWebSocketUpgrade()) continue;
            sb.append(k).append(": ").append(e.getValue()).append("\r\n");
        }
        sb.append("X-Forwarded-For: ").append(clientIp).append("\r\n");
        sb.append("X-Forwarded-Proto: ").append(proto).append("\r\n");
        if (!r.isWebSocketUpgrade()) sb.append("Connection: close\r\n");
        sb.append("\r\n");
        out.write(sb.toString().getBytes("ISO-8859-1"));
        out.write(r.body);
        out.flush();
    }

    /** Chép response thô về client, trả về mã trạng thái để ghi log. */
    private int pipeResponse(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        int n, status = 0; boolean first = true;
        while ((n = in.read(buf)) != -1) {
            if (first) {
                String head = new String(buf, 0, Math.min(n, 16), "ISO-8859-1");
                String[] p = head.split(" ");
                if (p.length > 1) try { status = Integer.parseInt(p[1].trim()); } catch (Exception ignored) {}
                first = false;
            }
            out.write(buf, 0, n);
        }
        out.flush();
        return status;
    }

    /** 14: sau handshake chép byte hai chiều (mỗi chiều một luồng). */
    private void tunnel(Socket a, Socket b) throws IOException {
        Thread t = new Thread(() -> copy(b, a));
        t.start();
        copy(a, b);
        try { t.join(); } catch (InterruptedException ignored) {}
}

    private void copy(Socket from, Socket to) {
        try (InputStream in = from.getInputStream(); OutputStream out = to.getOutputStream()) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) != -1) { out.write(buf, 0, n); out.flush(); }
        } catch (IOException ignored) {
        } finally {
            try { to.shutdownOutput(); } catch (IOException ignored) {}
        }
    }

    private void respond(OutputStream out, int code, String text) throws IOException {
        String body = text;
        out.write(("HTTP/1.1 " + code + " " + text + "\r\nContent-Type: text/plain\r\n"
                + "Content-Length: " + body.length() + "\r\nConnection: close\r\n\r\n" + body)
                .getBytes("ISO-8859-1"));
        out.flush();
    }
}