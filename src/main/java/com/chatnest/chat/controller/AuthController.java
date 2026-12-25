package com.chatnest.chat.controller;

import com.chatnest.chat.dto.request.LoginRequest;
import com.chatnest.chat.dto.request.RegisterRequest;
import com.chatnest.chat.dto.response.AuthResponse;
import com.chatnest.chat.dto.response.UserResponse;
import com.chatnest.chat.model.Principal;
import com.chatnest.chat.security.PrincipalResolver;
import com.chatnest.chat.service.AuthService;
import com.chatnest.chat.service.EmailVerificationService;
import com.chatnest.chat.util.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final PrincipalResolver principalResolver;
    private final EmailVerificationService emailVerification;

    public AuthController(
            AuthService authService,
            PrincipalResolver principalResolver,
            EmailVerificationService emailVerification
    ) {
        this.authService = authService;
        this.principalResolver = principalResolver;
        this.emailVerification = emailVerification;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {

        AuthResponse response = authService.register(request);

        // Gửi mã xác thực tới email vừa đăng ký.
        // emailVerification.startForUsername(request.username());

        return response;
    }

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest http,
            HttpServletResponse servletResponse
    ) {
        // 1. Kiểm tra xác thực email 
        // emailVerification.requireVerifiedByIdentifier(request.identifier());

        // 2. Đăng nhập
        AuthResponse response = authService.login(
                request,
                ClientIpResolver.getClientIp(http)
        );

        // 3. Gắn token vào HttpOnly Cookie 
        ResponseCookie cookie = ResponseCookie.from("token", response.token())
                .httpOnly(true)
                .secure(true)      // Render chạy HTTPS
                .sameSite("Lax")   // Dùng "None" nếu frontend và backend khác domain
                .path("/")
                .build();          // Không đặt maxAge -> đóng trình duyệt tự xóa

        servletResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        return response;
    }

    /** Kiểm tra token còn hiệu lực và lấy thông tin tài khoản. */
    @GetMapping("/me")
    public UserResponse me(HttpServletRequest http) {

        Principal p = principalResolver.require(http);

        String userId = p.id().substring(2);

        return authService.getUser(userId);
    }
}