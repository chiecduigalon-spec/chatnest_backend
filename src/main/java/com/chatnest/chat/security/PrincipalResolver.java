package com.chatnest.chat.security;

import com.chatnest.chat.exception.UnauthorizedException;
import com.chatnest.chat.model.Principal;
import com.chatnest.chat.service.EmailVerificationService;
import com.chatnest.chat.service.JwtService;
import org.springframework.stereotype.Component;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

@Component
public class PrincipalResolver {

    private final JwtService jwt;
    private final EmailVerificationService emailVerification;

    public PrincipalResolver(JwtService jwt, EmailVerificationService emailVerification) {
        this.jwt = jwt;
        this.emailVerification = emailVerification;
    }

    /**không có header: khách
     * có header nhưng sai token: 401
     * token đúng nhưng email chưa xác thực: 403 EMAIL_NOT_VERIFIED
     */

    public Optional<Principal> resolvePrincipal(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || header.isBlank()) {
            return Optional.empty();
        }

        if (!header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Header Authorization không hợp lệ");
        }

        return jwt.parse(header.substring(7).trim())
                .map(t -> {
                    emailVerification.requireVerifiedById(String.valueOf(t.userId()));
                    return new Principal("u_" + t.userId(), t.username(), false);
                })
                .or(() -> {throw  new UnauthorizedException("Token không hợp lệ");});
    }

    public Principal require(HttpServletRequest request){
        return resolvePrincipal(request)
                .orElseThrow(()-> new UnauthorizedException("Bạn cần đăng nhập!"));
    }
}