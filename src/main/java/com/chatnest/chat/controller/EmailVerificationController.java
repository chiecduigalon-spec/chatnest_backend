package com.chatnest.chat.controller;

import com.chatnest.chat.service.EmailVerificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * POST /api/auth/email/verify  {username, code}  -> {verified: true}
 * POST /api/auth/email/resend  {username}        -> {sent: true}
 */
@RestController
@RequestMapping("/api/auth/email")
public class EmailVerificationController {

    public record VerifyRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Pattern(regexp = "\\d{6}", message = "Mã gồm 6 chữ số") String code) {}

    public record ResendRequest(@NotBlank @Size(max = 50) String username) {}

    private final EmailVerificationService verification;

    public EmailVerificationController(EmailVerificationService verification) {
        this.verification = verification;
    }

    @PostMapping("/verify")
    public Map<String, Object> verify(@Valid @RequestBody VerifyRequest request) {
        verification.verify(request.username(), request.code());
        return Map.of("verified", true);
    }

    @PostMapping("/resend")
    public Map<String, Object> resend(@Valid @RequestBody ResendRequest request) {
        verification.resend(request.username());
        return Map.of("sent", true);
    }
}
