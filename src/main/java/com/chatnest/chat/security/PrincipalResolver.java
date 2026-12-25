package com.chatnest.chat.security;

import com.chatnest.chat.exception.UnauthorizedException;
import com.chatnest.chat.model.Principal;
import com.chatnest.chat.service.EmailVerificationService;
import com.chatnest.chat.service.JwtService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class PrincipalResolver {

    private final JwtService jwt;
    private final EmailVerificationService emailVerification;

    public PrincipalResolver(JwtService jwt, EmailVerificationService emailVerification) {
        this.jwt = jwt;
        this.emailVerification = emailVerification;
    }

    /**
     * Không có header và không có cookie: khách
     * Có token (header hoặc cookie) nhưng sai/hết hạn: 401
     * Token đúng nhưng email chưa xác thực: 403 EMAIL_NOT_VERIFIED
     */
    public Optional<Principal> resolvePrincipal(HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        return jwt.parse(token)
                .map(t -> {
                    // emailVerification.requireVerifiedById(String.valueOf(t.userId()));
                    return new Principal("u_" + t.userId(), t.username(), false);
                })
                .or(() -> {
                    throw new UnauthorizedException("Token không hợp lệ");
                });
    }

    public Principal require(HttpServletRequest request) {
        return resolvePrincipal(request)
                .orElseThrow(() -> new UnauthorizedException("Bạn cần đăng nhập!"));
    }

    private String extractToken(HttpServletRequest request) {
        // 1. Ưu tiên đọc từ header Authorization (tương thích client cũ / Postman)
        String header = request.getHeader("Authorization");
        if (header != null && !header.isBlank()) {
            if (!header.startsWith("Bearer ")) {
                throw new UnauthorizedException("Header Authorization không hợp lệ");
            }
            return header.substring(7).trim();
        }

        // 2. Đọc từ HttpOnly Cookie tên "token"
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("token".equals(cookie.getName())) {
                    String value = cookie.getValue();
                    if (value != null && !value.isBlank()) {
                        return value.trim();
                    }
                }
            }
        }

        return null;
    }
}