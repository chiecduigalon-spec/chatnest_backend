package com.chatnest.chat.service;

import com.chatnest.chat.exception.FriendException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kết bạn: gửi / chấp nhận / từ chối / hủy lời mời, danh sách bạn, hủy kết bạn, tìm người dùng.
 * Mỗi cặp người dùng chỉ có một dòng trong bảng friendships (xem V4). Chỉ tài khoản đã xác thực email mới tìm thấy được.
 */
@Service
public class FriendService {

    private static final int MAX_PENDING_SENT = 50;
    private static final int MAX_SEARCHES_PER_MINUTE = 30;
    private static final int MIN_QUERY_LENGTH = 2;

    public record FriendDto(String userId, String username, String since) {}

    public record RequestDto(long id, String userId, String username, String createdAt) {}

    /** relation: NONE, FRIEND, REQUEST_SENT, REQUEST_RECEIVED. requestId có giá trị khi đang có lời mời. */
    public record SearchDto(String userId, String username, String relation, Long requestId) {}

    public record Overview(List<FriendDto> friends, List<RequestDto> incoming, List<RequestDto> outgoing) {}

    private record Target(String id, String username) {}

    private record Existing(long id, String requesterId, String status) {}

    private final JdbcTemplate jdbc;
    private final Map<String, ArrayDeque<Long>> searchHits = new ConcurrentHashMap<>();

    /** false khi đang tắt xác thực email: tìm được cả tài khoản chưa xác thực. */
    private final boolean verifyEnabled;

    public FriendService(JdbcTemplate jdbc,
                         @org.springframework.beans.factory.annotation.Value("${app.verify.enabled:false}") boolean verifyEnabled) {
        this.jdbc = jdbc;
        this.verifyEnabled = verifyEnabled;
    }

    /* ======================= đọc ======================= */

    public Overview overview(String me) {
        return new Overview(friends(me), incoming(me), outgoing(me));
    }

    public List<FriendDto> friends(String me) {
        return jdbc.query("""
                SELECT u.id, u.username, f.responded_at
                FROM friendships f
                JOIN users u ON u.id = CASE WHEN f.requester_id = ? THEN f.addressee_id ELSE f.requester_id END
                WHERE f.status = 'ACCEPTED' AND (f.requester_id = ? OR f.addressee_id = ?)
                ORDER BY u.username_lower
                """,
                (rs, i) -> new FriendDto(rs.getString("id"), rs.getString("username"),
                        iso(rs.getObject("responded_at", OffsetDateTime.class))),
                me, me, me);
    }

    public List<RequestDto> incoming(String me) {
        return jdbc.query("""
                SELECT f.id, u.id AS user_id, u.username, f.created_at
                FROM friendships f
                JOIN users u ON u.id = f.requester_id
                WHERE f.addressee_id = ? AND f.status = 'PENDING'
                ORDER BY f.created_at DESC
                """,
                (rs, i) -> new RequestDto(rs.getLong("id"), rs.getString("user_id"), rs.getString("username"),
                        iso(rs.getObject("created_at", OffsetDateTime.class))),
                me);
    }

    public List<RequestDto> outgoing(String me) {
        return jdbc.query("""
                SELECT f.id, u.id AS user_id, u.username, f.created_at
                FROM friendships f
                JOIN users u ON u.id = f.addressee_id
                WHERE f.requester_id = ? AND f.status = 'PENDING'
                ORDER BY f.created_at DESC
                """,
                (rs, i) -> new RequestDto(rs.getLong("id"), rs.getString("user_id"), rs.getString("username"),
                        iso(rs.getObject("created_at", OffsetDateTime.class))),
                me);
    }

    public int incomingCount(String me) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM friendships WHERE addressee_id = ? AND status = 'PENDING'", Integer.class, me);
        return n == null ? 0 : n;
    }

    /** Tìm theo một phần username. Trả tối đa 10 người, kèm mối quan hệ hiện tại với người đang tìm. */
    public List<SearchDto> search(String me, String query) {
        String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        if (q.length() < MIN_QUERY_LENGTH) return List.of();
        if (q.length() > 20) q = q.substring(0, 20);
        checkSearchRate(me);

        return jdbc.query("""
                SELECT u.id, u.username, f.id AS request_id, f.status, f.requester_id
                FROM users u
                LEFT JOIN friendships f
                       ON LEAST(f.requester_id, f.addressee_id) = LEAST(u.id, ?)
                      AND GREATEST(f.requester_id, f.addressee_id) = GREATEST(u.id, ?)
                WHERE u.id <> ? AND (u.email_verified = TRUE OR ?) AND strpos(u.username_lower, ?) > 0
                ORDER BY (u.username_lower = ?) DESC, u.username_lower
                LIMIT 10
                """,
                (rs, i) -> {
                    String status = rs.getString("status");
                    long requestId = rs.getLong("request_id");
                    boolean hasRow = status != null;
                    String relation;
                    if (!hasRow) relation = "NONE";
                    else if (status.equals("ACCEPTED")) relation = "FRIEND";
                    else relation = me.equals(rs.getString("requester_id")) ? "REQUEST_SENT" : "REQUEST_RECEIVED";
                    return new SearchDto(rs.getString("id"), rs.getString("username"), relation,
                            hasRow && !relation.equals("FRIEND") ? requestId : null);
                },
                me, me, me, !verifyEnabled, q, q);
    }

    /* ======================= ghi ======================= */

    /**
     * Gửi lời mời kết bạn. Nếu người kia đã gửi lời mời cho mình trước đó thì hai bên thành bạn luôn.
     * Trả "PENDING" hoặc "ACCEPTED".
     */
    public String sendRequest(String me, String targetUsername) {
        String name = targetUsername == null ? "" : targetUsername.strip().toLowerCase(Locale.ROOT);
        List<Target> found = jdbc.query(
                "SELECT id, username FROM users WHERE username_lower = ? AND (email_verified = TRUE OR ?)",
                (rs, i) -> new Target(rs.getString("id"), rs.getString("username")), name, !verifyEnabled);
        if (found.isEmpty()) {
            throw new FriendException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng này");
        }
        Target target = found.get(0);
        if (target.id().equals(me)) {
            throw new FriendException(HttpStatus.BAD_REQUEST, "CANNOT_ADD_SELF", "Bạn không thể kết bạn với chính mình");
        }

        List<Existing> rows = jdbc.query("""
                SELECT id, requester_id, status FROM friendships
                WHERE LEAST(requester_id, addressee_id) = LEAST(?, ?)
                  AND GREATEST(requester_id, addressee_id) = GREATEST(?, ?)
                """,
                (rs, i) -> new Existing(rs.getLong("id"), rs.getString("requester_id"), rs.getString("status")),
                me, target.id(), me, target.id());

        if (!rows.isEmpty()) {
            Existing e = rows.get(0);
            if (e.status().equals("ACCEPTED")) {
                throw new FriendException(HttpStatus.CONFLICT, "ALREADY_FRIENDS", "Hai bạn đã là bạn bè");
            }
            if (e.requesterId().equals(me)) {
                throw new FriendException(HttpStatus.CONFLICT, "REQUEST_EXISTS", "Bạn đã gửi lời mời cho người này rồi");
            }
            // Người kia đã mời mình trước: chấp nhận luôn
            int n = jdbc.update("""
                    UPDATE friendships SET status = 'ACCEPTED', responded_at = ?
                    WHERE id = ? AND status = 'PENDING'
                    """, utc(Instant.now()), e.id());
            if (n == 1) return "ACCEPTED";
            throw new FriendException(HttpStatus.CONFLICT, "REQUEST_EXISTS", "Trạng thái lời mời đã thay đổi, hãy thử lại");
        }

        Integer pending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM friendships WHERE requester_id = ? AND status = 'PENDING'", Integer.class, me);
        if (pending != null && pending >= MAX_PENDING_SENT) {
            throw new FriendException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
                    "Bạn đang có quá nhiều lời mời chưa được trả lời (tối đa " + MAX_PENDING_SENT + ")");
        }
        try {
            jdbc.update("""
                    INSERT INTO friendships (requester_id, addressee_id, status, created_at)
                    VALUES (?, ?, 'PENDING', ?)
                    """, me, target.id(), utc(Instant.now()));
        } catch (DuplicateKeyException e) {
            throw new FriendException(HttpStatus.CONFLICT, "REQUEST_EXISTS", "Lời mời đã tồn tại");
        }
        return "PENDING";
    }

    /** Người nhận chấp nhận (accept=true) hoặc từ chối (accept=false) một lời mời. */
    public void respond(String me, long requestId, boolean accept) {
        int n;
        if (accept) {
            n = jdbc.update("""
                    UPDATE friendships SET status = 'ACCEPTED', responded_at = ?
                    WHERE id = ? AND addressee_id = ? AND status = 'PENDING'
                    """, utc(Instant.now()), requestId, me);
        } else {
            n = jdbc.update("DELETE FROM friendships WHERE id = ? AND addressee_id = ? AND status = 'PENDING'",
                    requestId, me);
        }
        if (n == 0) notFoundRequest();
    }

    /** Người gửi rút lại lời mời. */
    public void cancel(String me, long requestId) {
        int n = jdbc.update("DELETE FROM friendships WHERE id = ? AND requester_id = ? AND status = 'PENDING'",
                requestId, me);
        if (n == 0) notFoundRequest();
    }

    public void unfriend(String me, String otherUserId) {
        int n = jdbc.update("""
                DELETE FROM friendships
                WHERE status = 'ACCEPTED'
                  AND ((requester_id = ? AND addressee_id = ?) OR (requester_id = ? AND addressee_id = ?))
                """, me, otherUserId, otherUserId, me);
        if (n == 0) {
            throw new FriendException(HttpStatus.NOT_FOUND, "NOT_FRIENDS", "Hai bạn chưa là bạn bè");
        }
    }

    public boolean areFriends(String a, String b) {
        Boolean r = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM friendships
                               WHERE status = 'ACCEPTED'
                                 AND LEAST(requester_id, addressee_id) = LEAST(?, ?)
                                 AND GREATEST(requester_id, addressee_id) = GREATEST(?, ?))
                """, Boolean.class, a, b, a, b);
        return Boolean.TRUE.equals(r);
    }

    /* ======================= hàm phụ ======================= */

    private static void notFoundRequest() {
        throw new FriendException(HttpStatus.NOT_FOUND, "REQUEST_NOT_FOUND", "Không tìm thấy lời mời này");
    }

    /** Tối đa 30 lần tìm mỗi phút cho mỗi người dùng (chống dò danh sách tài khoản). */
    private void checkSearchRate(String me) {
        long now = System.currentTimeMillis();
        ArrayDeque<Long> hits = searchHits.computeIfAbsent(me, k -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty() && now - hits.peekFirst() > 60_000) hits.pollFirst();
            if (hits.size() >= MAX_SEARCHES_PER_MINUTE) {
                throw new FriendException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_SEARCHES",
                        "Bạn tìm kiếm quá nhanh, hãy thử lại sau ít phút");
            }
            hits.addLast(now);
        }
    }

    private static OffsetDateTime utc(Instant i) {
        return OffsetDateTime.ofInstant(i, ZoneOffset.UTC);
    }

    private static String iso(OffsetDateTime t) {
        return t == null ? null : t.toInstant().toString();
    }
}
