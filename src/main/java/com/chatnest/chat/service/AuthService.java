package com.chatnest.chat.service;

import com.chatnest.chat.dto.request.LoginRequest;
import com.chatnest.chat.dto.request.RegisterRequest;
import com.chatnest.chat.dto.response.AuthResponse;
import com.chatnest.chat.dto.response.UserResponse;
import com.chatnest.chat.exception.InvalidCredentialsException;
import com.chatnest.chat.exception.UsernameTakenException;
import com.chatnest.chat.exception.ApiException;
import com.chatnest.chat.model.User;
import com.chatnest.chat.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.chatnest.chat.util.IdGenerator;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepo;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginAttemptLimiter limiter;
    private final String dummyHash;      // so sánh giả khi không tìm thấy user, để thời gian phản hồi không lộ

    public AuthService(UserRepository userRepo, PasswordEncoder encoder,
                       JwtService jwt, LoginAttemptLimiter limiter) {
        this.userRepo = userRepo;
        this.encoder = encoder;
        this.jwt = jwt;
        this.limiter = limiter;
        this.dummyHash = encoder.encode("dummy-password-for-timing");
    }

    public AuthResponse register(RegisterRequest req) {
        String id;
        do{
            id = IdGenerator.newUserId();
        } while(userRepo.existsById(id));

        String username = req.username().trim();
        String lower = username.toLowerCase(Locale.ROOT);
        String email = req.email().trim().toLowerCase(Locale.ROOT);

        // BCrypt chỉ dùng tối đa 72 byte đầu, mật khẩu dài hơn sẽ bị cắt âm thầm
        if (req.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_LONG",
                    "Mật khẩu quá dài (tối đa 72 byte)");
        }
        if (userRepo.existsByUsernameLower(lower) || userRepo.existsByEmail(email)) {
            throw new UsernameTakenException();
        }

        User user;
        try {
            user = userRepo.saveAndFlush(new User(id, email, username, encoder.encode(req.password())));
        } catch (DataIntegrityViolationException e) {
            // Hai người đăng ký cùng tên cùng lúc: ràng buộc unique của DB chặn người sau
            throw new UsernameTakenException();
        }

        log.info("Đăng ký tài khoản id={} username={}", user.getId(), user.getUsername());
        return toResponse(user);
    }

    public AuthResponse login(LoginRequest req, String ip) {
        String lower = req.identifier().trim().toLowerCase(Locale.ROOT);
        String key = ip + "|" + lower;

        limiter.check(key);

        User user = (lower.contains("@")) ? userRepo.findByEmail(lower).orElse(null) : userRepo.findByUsernameLower(lower).orElse(null);
        boolean ok;
        if (user == null) {
            encoder.matches(req.password(), dummyHash);   // tốn thời gian như bình thường
            ok = false;
        } else {
            ok = encoder.matches(req.password(), user.getPasswordHash());
        }

        if (!ok) {
            limiter.recordFailure(key);
            log.warn("Đăng nhập sai username={} ip={}", lower, ip);
            throw new InvalidCredentialsException();
        }

        limiter.recordSuccess(key);
        log.info("Đăng nhập id={} ip={}", user.getId(), ip);
        return toResponse(user);
    }

    public UserResponse getUser(String userId) {
        User u = userRepo.findById(userId)
                .orElseThrow(() -> new com.chatnest.chat.exception.UnauthorizedException(
                        "Tài khoản không còn tồn tại"));
        return new UserResponse(u.getId(), u.getUsername());
    }

    private AuthResponse toResponse(User user) {
        String token = jwt.issue(user.getId(), user.getUsername());
        return new AuthResponse(token, new UserResponse(user.getId(), user.getUsername()));
    }
}