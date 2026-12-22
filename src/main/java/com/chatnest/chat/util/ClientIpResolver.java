package com.chatnest.chat.util;

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

/**Lấy ip thật của người dùng. khi người dùng đi qua proxy backend chỉ thấy kết nối đến từ ip của proxy.
 * requestRemoteAddr() luôn trả về ip đó -> mọi người trong như cùng một người**/
public final class ClientIpResolver {

    //ip của proxy đáng tin cậy.
    //deploy bằng Docker, thêm ip/ dải mạng của controller proxy
    private static final Set<String> TRUSTED_PROXIES = Set.of(
            "127.0.0.1",
            "0:0:0:0:0:0:0:1",
            "::1",
            "172.16.0.0/12",
            "10.0.0.0/8",
            "192.168.0.0/16"
    );

    private ClientIpResolver() {}

    public static String getClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();

        // Kết nối không đến từ proxy của mình -> không tin cậy header
        if (!isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }

        String xff = request.getHeader("X-Forwarded-For");
        if(xff == null || xff.isBlank()) {
            return remoteAddr;
        }

        String[] parts = xff.split(",");
        // tin cậy proxy, ghi đè giá trị
        for(int i =parts.length -1 ; i>=0; i--) {
            String ip = parts[i].trim();
            if(!isValidIp(ip)) {
                return ip;
            }
        }
        return remoteAddr;
    }

    private static boolean isTrustedProxy(String ip) {
        if (TRUSTED_PROXIES.contains(ip)) {
            return true;
        }

        for (String proxy : TRUSTED_PROXIES) {
            if (proxy.contains("/") && isInIpv4Cidr(ip, proxy)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isInIpv4Cidr(String ip, String cidr) {
        String[] cidrParts = cidr.split("/", 2);
        int prefixLength = Integer.parseInt(cidrParts[1]);
        long ipValue = ipv4ToLong(ip);
        long networkValue = ipv4ToLong(cidrParts[0]);
        if (ipValue < 0 || networkValue < 0) {
            return false;
        }

        long mask = prefixLength == 0 ? 0 : 0xffffffffL << (32 - prefixLength);
        return (ipValue & mask) == (networkValue & mask);
    }

    private static long ipv4ToLong(String ip) {
        String[] octets = ip.split("\\.", -1);
        if (octets.length != 4) {
            return -1;
        }

        long value = 0;
        for (String octet : octets) {
            try {
                int part = Integer.parseInt(octet);
                if (part < 0 || part > 255) {
                    return -1;
                }
                value = (value << 8) | part;
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return value;
    }

    private static boolean isValidIp(String s){
        return s.length()>= 2 && s.length()<=45 && s.matches("^[0-9a-fA-F:.]+$");
    }
}
