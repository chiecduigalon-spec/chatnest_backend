package com.chatnest.chat.security;

import com.chatnest.chat.exception.UnauthorizedException;
import com.chatnest.chat.model.Principal;
import com.chatnest.chat.service.JwtService;
import org.springframework.stereotype.Component;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

@Component
public class PrincipalResolver {

    private final JwtService jwt;

    public PrincipalResolver(JwtService jwt) {
        this.jwt = jwt;
    }

    /**không có header: khách
     * có header nhưng sai token: 401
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
                .map(t -> new Principal("u_" + t.userId(), t.username(), false))
                .or(() -> {throw  new UnauthorizedException("Token không hợp lệ");});
    }

    public Principal require(HttpServletRequest request){
        return resolvePrincipal(request)
                .orElseThrow(()-> new UnauthorizedException("Bạn cần đăng nhập!"));
    }
}
