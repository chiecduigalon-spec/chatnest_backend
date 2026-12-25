package com.chatnest.chat.service;

import com.chatnest.chat.exception.EmailNotVerifiedException;
import com.chatnest.chat.exception.VerificationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class EmailVerificationService {

    private static final Logger log =
            LoggerFactory.getLogger(EmailVerificationService.class);

    private static final SecureRandom RANDOM = new SecureRandom();

    private record UserRow(
            String id,
            String username,
            String email,
            boolean verified
    ) {}

    private record Stored(String hash, Instant expiresAt) {}

    private record SendMeta(
            Instant lastSentAt,
            int sentCount,
            Instant windowStart
    ) {}

    private final JdbcTemplate jdbc;
    private final MailService mail;
    private final byte[] secret;
    private final int ttlMinutes;
    private final int maxAttempts;
    private final int cooldownSeconds;
    private final int maxSendsPerHour;
    private final int unverifiedTtlHours;
    private final boolean verifyEnabled;

    public EmailVerificationService(
            JdbcTemplate jdbc,
            MailService mail,
            @Value("${chatnest.auth.jwt-secret}") String secret,
            @Value("${app.verify.code-ttl-minutes:10}") int ttlMinutes,
            @Value("${app.verify.max-attempts:5}") int maxAttempts,
            @Value("${app.verify.resend-cooldown-seconds:60}") int cooldownSeconds,
            @Value("${app.verify.max-sends-per-hour:5}") int maxSendsPerHour,
            @Value("${app.verify.unverified-ttl-hours:24}") int unverifiedTtlHours,
            @Value("${app.verify.enabled:false}") boolean verifyEnabled
    ) {
        this.verifyEnabled = verifyEnabled;
        this.jdbc = jdbc;
        this.mail = mail;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlMinutes = ttlMinutes;
        this.maxAttempts = maxAttempts;
        this.cooldownSeconds = cooldownSeconds;
        this.maxSendsPerHour = maxSendsPerHour;
        this.unverifiedTtlHours = unverifiedTtlHours;
    }

    /* ================= Các hàm được controller gọi ================= */

    /**
     * Gọi ngay sau khi đăng ký thành công:
     * gửi mã xác thực đầu tiên.
     */
    public void startForUsername(String username) {

        Optional<UserRow> user = findUser(username);

        if (user.isEmpty() || user.get().verified()) {
            return;
        }

        try {
            sendNewCode(user.get());
        } catch (RuntimeException e) {
            log.warn(
                    "Khong gui duoc ma xac thuc cho '{}': {}",
                    username,
                    e.getMessage()
            );
        }
    }

    /**
     * Kiểm tra xác thực bằng username hoặc email.
     * Nếu chưa xác thực thì gửi mã khi cần và báo lỗi.
     */
    public void requireVerifiedByIdentifier(String identifier) {

        Optional<UserRow> user = findUser(identifier);

        if (user.isEmpty() || user.get().verified()) {
            return;
        }

        if (!hasActiveCode(user.get().id())) {
            try {
                sendNewCode(user.get());
            } catch (RuntimeException e) {
                log.warn(
                        "Khong gui duoc ma xac thuc cho '{}': {}",
                        identifier,
                        e.getMessage()
                );
            }
        }

        throw new EmailNotVerifiedException(
                "Email chưa được xác thực. Mã xác thực đã được gửi tới "
                        + mask(user.get().email())
        );
    }

    /**
     * Dùng cho token:
     * tài khoản chưa xác thực thì token chưa có giá trị.
     */
    public void requireVerifiedById(String userId) {

        if (!isVerifiedById(userId)) {
            throw new EmailNotVerifiedException(
                    "Email chưa được xác thực"
            );
        }
    }

    /**
     * Gửi lại mã xác thực.
     * Tài khoản không tồn tại hoặc đã xác thực thì im lặng.
     */
    public void resend(String username) {

        Optional<UserRow> user = findUser(username);

        if (user.isEmpty() || user.get().verified()) {
            return;
        }

        sendNewCode(user.get());
    }

    /**
     * Kiểm tra mã xác thực.
     */
    public void verify(String username, String code) {

        UserRow user = findUser(username)
                .orElseThrow(EmailVerificationService::invalidCode);

        if (user.verified()) {
            return;
        }

        List<Stored> rows = jdbc.query(
                """
                UPDATE email_verifications
                SET attempts = attempts + 1
                WHERE user_id = ? AND attempts < ?
                RETURNING code_hash, expires_at
                """,
                (rs, i) -> new Stored(
                        rs.getString("code_hash"),
                        rs.getObject(
                                "expires_at",
                                OffsetDateTime.class
                        ).toInstant()
                ),
                user.id(),
                maxAttempts
        );

        if (rows.isEmpty()) {

            Boolean hasRow = jdbc.queryForObject(
                    """
                    SELECT EXISTS (
                        SELECT 1
                        FROM email_verifications
                        WHERE user_id = ?
                    )
                    """,
                    Boolean.class,
                    user.id()
            );

            if (Boolean.TRUE.equals(hasRow)) {
                throw new VerificationException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "TOO_MANY_ATTEMPTS",
                        "Bạn đã nhập sai quá nhiều lần. "
                                + "Hãy bấm \"Gửi lại mã\" để nhận mã mới"
                );
            }

            throw new VerificationException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_CODE",
                    "Chưa có mã xác thực. Hãy bấm \"Gửi lại mã\""
            );
        }

        Stored stored = rows.get(0);

        if (Instant.now().isAfter(stored.expiresAt())) {
            throw new VerificationException(
                    HttpStatus.BAD_REQUEST,
                    "CODE_EXPIRED",
                    "Mã đã hết hạn. "
                            + "Hãy bấm \"Gửi lại mã\" để nhận mã mới"
            );
        }

        byte[] expected = stored.hash().getBytes(StandardCharsets.UTF_8);

        byte[] actual = hash(
                user.id(),
                code == null ? "" : code.strip()
        ).getBytes(StandardCharsets.UTF_8);

        if (!MessageDigest.isEqual(expected, actual)) {
            throw invalidCode();
        }

        jdbc.update(
                "UPDATE users SET email_verified = TRUE WHERE id = ?",
                user.id()
        );

        jdbc.update(
                "DELETE FROM email_verifications WHERE user_id = ?",
                user.id()
        );

        log.info(
                "Tai khoan '{}' da xac thuc email",
                user.username()
        );
    }

    /* ================= Dọn dẹp ================= */

    @Scheduled(fixedDelay = 3_600_000)
    public void deleteStaleUnverifiedUsers() {

        // Đang tắt xác thực email thì KHÔNG được xóa tài khoản chưa xác thực
        if (!verifyEnabled) {
            return;
        }

        try {
            int n = jdbc.update(
                    """
                    DELETE FROM users
                    WHERE email_verified = FALSE AND created_at < ?
                    """,
                    utc(
                            Instant.now().minus(
                                    Duration.ofHours(unverifiedTtlHours)
                            )
                    )
            );

            if (n > 0) {
                log.info(
                        "Da xoa {} tai khoan chua xac thuc email qua {} gio",
                        n,
                        unverifiedTtlHours
                );
            }

        } catch (RuntimeException e) {
            log.warn(
                    "Khong don duoc tai khoan chua xac thuc: {}",
                    e.getMessage()
            );
        }
    }

    /* ================= Hàm phụ ================= */

    /**
     * Gửi mã xác thực mới.
     */
    private void sendNewCode(UserRow user) {

        Instant now = Instant.now();

        int sentCount = 1;
        Instant windowStart = now;

        List<SendMeta> rows = jdbc.query(
                """
                SELECT last_sent_at, sent_count, sent_window_start
                FROM email_verifications
                WHERE user_id = ?
                """,
                (rs, i) -> new SendMeta(
                        rs.getObject(
                                "last_sent_at",
                                OffsetDateTime.class
                        ).toInstant(),
                        rs.getInt("sent_count"),
                        rs.getObject(
                                "sent_window_start",
                                OffsetDateTime.class
                        ).toInstant()
                ),
                user.id()
        );

        if (!rows.isEmpty()) {

            SendMeta meta = rows.get(0);

            long since = Duration.between(
                    meta.lastSentAt(),
                    now
            ).getSeconds();

            if (since < cooldownSeconds) {
                throw new VerificationException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "RESEND_TOO_SOON",
                        "Vui lòng đợi "
                                + (cooldownSeconds - since)
                                + " giây rồi gửi lại"
                );
            }

            if (Duration.between(
                    meta.windowStart(),
                    now
            ).toHours() < 1) {

                if (meta.sentCount() >= maxSendsPerHour) {
                    throw new VerificationException(
                            HttpStatus.TOO_MANY_REQUESTS,
                            "TOO_MANY_SENDS",
                            "Bạn đã yêu cầu mã quá nhiều lần. "
                                    + "Hãy thử lại sau 1 giờ"
                    );
                }

                sentCount = meta.sentCount() + 1;
                windowStart = meta.windowStart();
            }
        }

        String code = String.format(
                "%06d",
                RANDOM.nextInt(1_000_000)
        );

        jdbc.update(
                """
                INSERT INTO email_verifications
                    (
                        user_id,
                        code_hash,
                        expires_at,
                        attempts,
                        last_sent_at,
                        sent_count,
                        sent_window_start
                    )
                VALUES (?, ?, ?, 0, ?, ?, ?)
                ON CONFLICT (user_id) DO UPDATE SET
                    code_hash = EXCLUDED.code_hash,
                    expires_at = EXCLUDED.expires_at,
                    attempts = 0,
                    last_sent_at = EXCLUDED.last_sent_at,
                    sent_count = EXCLUDED.sent_count,
                    sent_window_start = EXCLUDED.sent_window_start
                """,
                user.id(),
                hash(user.id(), code),
                utc(now.plus(Duration.ofMinutes(ttlMinutes))),
                utc(now),
                sentCount,
                utc(windowStart)
        );

        mail.sendVerificationCode(
                user.email(),
                user.username(),
                code,
                ttlMinutes
        );
    }

    /**
     * Kiểm tra còn mã xác thực hiệu lực hay không.
     */
    private boolean hasActiveCode(String userId) {

        Boolean active = jdbc.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1
                    FROM email_verifications
                    WHERE user_id = ? AND expires_at > ?
                )
                """,
                Boolean.class,
                userId,
                utc(Instant.now())
        );

        return Boolean.TRUE.equals(active);
    }

    /**
     * Kiểm tra trạng thái xác thực theo ID.
     */
    private boolean isVerifiedById(String userId) {

        List<Boolean> rows = jdbc.query(
                """
                SELECT email_verified
                FROM users
                WHERE id = ?
                """,
                (rs, i) -> rs.getBoolean(1),
                userId
        );

        return rows.isEmpty() || rows.get(0);
    }

    /**
     * Tìm tài khoản bằng username hoặc email.
     */
    private Optional<UserRow> findUser(String identifier) {

        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }

        String value = identifier.strip().toLowerCase(Locale.ROOT);

        List<UserRow> rows = jdbc.query(
                """
                SELECT id, username, email, email_verified
                FROM users
                WHERE username_lower = ? OR lower(email) = ?
                """,
                (rs, i) -> new UserRow(
                        rs.getString("id"),
                        rs.getString("username"),
                        rs.getString("email"),
                        rs.getBoolean("email_verified")
                ),
                value,
                value
        );

        return rows.stream().findFirst();
    }

    /**
     * Tạo HMAC-SHA256 cho mã xác thực.
     */
    private String hash(String userId, String code) {

        try {
            Mac mac = Mac.getInstance("HmacSHA256");

            mac.init(
                    new SecretKeySpec(secret, "HmacSHA256")
            );

            return HexFormat.of().formatHex(
                    mac.doFinal(
                            (userId + ":" + code)
                                    .getBytes(StandardCharsets.UTF_8)
                    )
            );

        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(
                    "Khong tao duoc ma bam",
                    e
            );
        }
    }

    private static VerificationException invalidCode() {

        return new VerificationException(
                HttpStatus.BAD_REQUEST,
                "INVALID_CODE",
                "Mã xác thực không đúng"
        );
    }

    private static OffsetDateTime utc(Instant i) {

        return OffsetDateTime.ofInstant(i, ZoneOffset.UTC);
    }

    /**
     * Che bớt email, ví dụ: h***@gmail.com
     */
    static String mask(String email) {

        if (email == null || email.isBlank()) {
            return "email đã đăng ký";
        }

        int at = email.indexOf('@');

        if (at < 0) {
            return "***";
        }

        if (at <= 1) {
            return "***" + email.substring(at);
        }

        return email.charAt(0) + "***" + email.substring(at);
    }
}