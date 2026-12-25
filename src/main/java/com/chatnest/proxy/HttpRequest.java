package com.chatnest.proxy;

import java.io.*;
import java.util.*;
import com.chatnest.proxy.PayloadTooLarge;

public class HttpRequest {
    public String method, path, version;
    public final Map<String, String> headers = new LinkedHashMap<>();   // khóa viết thường
    public byte[] body = new byte[0];
    private static long limitFor(String path) {
            // Upload là POST /api/rooms/{roomId}/files: 11MB = file 10MB + phần bao multipart
            return path.matches("/api/rooms/[^/]+/files(\\?.*)?") ? 11L * 1024 * 1024 : 1L * 1024 * 1024;
        }

    public static HttpRequest parse(InputStream in) throws IOException {
        String line = readLine(in);
        if (line == null || line.isEmpty()) return null;
        String[] p = line.split(" ");
        if (p.length != 3) throw new IOException("Request line sai");
        HttpRequest r = new HttpRequest();
        r.method = p[0]; r.path = p[1]; r.version = p[2];

        int total = 0;
        String h;
        while ((h = readLine(in)) != null && !h.isEmpty()) {
            if (++total > 100) throw new IOException("Quá nhiều header");
            int i = h.indexOf(':');
            if (i > 0) r.headers.put(h.substring(0, i).trim().toLowerCase(), h.substring(i + 1).trim());
        }
    

        // trong parse(), thay đoạn đọc body:
        String cl = r.headers.get("content-length");
        if (cl != null) {
            long n = Long.parseLong(cl);
            if (n < 0 || n > limitFor(r.path)) throw new PayloadTooLarge();   // trả 413
            r.body = in.readNBytes((int) n);
        }
        return r;
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c, prev = -1;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            b.write(c);
            if (b.size() > 8192) throw new IOException("Dòng quá dài");
        }
        if (c == -1 && b.size() == 0) return null;
        String s = b.toString("ISO-8859-1");
        return s.endsWith("\r") ? s.substring(0, s.length() - 1) : s;
    }

    public boolean isWebSocketUpgrade() {
        return "websocket".equalsIgnoreCase(headers.getOrDefault("upgrade", ""));
    }
}