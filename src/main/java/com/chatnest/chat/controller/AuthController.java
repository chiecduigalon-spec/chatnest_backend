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
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
        emailVerification.startForUsername(request.username());

        return response;
    }

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest http
    ) {
        AuthResponse response = authService.login(
                request,
                ClientIpResolver.getClientIp(http)
        );

        // Kiểm tra xác thực email bằng username hoặc email.
        emailVerification.requireVerifiedByIdentifier(
                request.identifier()
        );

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