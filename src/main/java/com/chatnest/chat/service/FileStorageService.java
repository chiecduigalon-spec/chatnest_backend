package com.chatnest.chat.service;

import com.chatnest.chat.exception.InvalidRoomRequestException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Lưu và quản lý file/ảnh người dùng tải lên.
 * - Nội dung file nằm trong thư mục app.upload.dir (mặc định ~/chatnest-uploads, NGOÀI thư mục dự án
 *   để Live Server không tải lại trang mỗi lần có file mới). Tên lưu là UUID ngẫu nhiên.
 * - Thông tin file (tên gốc, dung lượng, phòng...) lưu trong bảng chat_files của PostgreSQL.
 * - Chỉ nhận đuôi file trong danh sách cho phép và kiểm tra nội dung (magic bytes).
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    public static final String IMAGE = "IMAGE";
    public static final String FILE = "FILE";

    /** Thông tin một file đã lưu. */
    public record StoredFile(String id, String roomId, String name, long size,
                             String kind, String storedName, String contentType) {}

    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "gif", "image/gif",
            "webp", "image/webp");

    private static final Map<String, String> FILE_TYPES = Map.of(
            "pdf", "application/pdf",
            "txt", "text/plain; charset=UTF-8",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "zip", "application/zip");

    private static final int MAX_DISPLAY_NAME = 100;
    private static final int MAX_FILES_PER_ROOM = 200;
    private static final long MAX_BYTES_PER_ROOM = 200L * 1024 * 1024;

    private Path baseDir;
    private final long maxBytes;
    private final JdbcTemplate jdbc;

    public FileStorageService(@Value("${app.upload.dir:${user.home}/chatnest-uploads}") String dir,
                              @Value("${app.upload.max-bytes:10485760}") long maxBytes,
                              JdbcTemplate jdbc) {
        this.baseDir = Paths.get(dir).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
        this.jdbc = jdbc;
    }

    @PostConstruct
    void init() {
        try {
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            log.warn("Không tạo được thư mục {} ({}), chuyển sang /tmp/chatnest-uploads", baseDir, e.getMessage());
            this.baseDir = Paths.get(System.getProperty("java.io.tmpdir"), "chatnest-uploads").toAbsolutePath().normalize();
            try {
                Files.createDirectories(this.baseDir);
            } catch (IOException ex) {
                throw new IllegalStateException("Không thể tạo thư mục lưu file tạm", ex);
            }
        }
        log.info("Thư mục lưu file tải lên: {}", baseDir);
    }

    public StoredFile store(String roomId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidRoomRequestException("File rỗng hoặc chưa chọn file");
        }
        if (file.getSize() > maxBytes) {
            throw new InvalidRoomRequestException(
                    "File quá lớn, tối đa " + (maxBytes / 1024 / 1024) + " MB");
        }

        String ext = extensionOf(cleanName(file.getOriginalFilename()));
        boolean image = IMAGE_TYPES.containsKey(ext);
        if (!image && !FILE_TYPES.containsKey(ext)) {
            throw new InvalidRoomRequestException(
                    "Định dạng không được hỗ trợ. Chỉ nhận: png, jpg, jpeg, gif, webp, pdf, txt, docx, xlsx, pptx, zip");
        }

        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(1024);
        } catch (IOException e) {
            throw new InvalidRoomRequestException("Không đọc được file");
        }
        if (!matchesSignature(ext, head)) {
            throw new InvalidRoomRequestException("Nội dung file không khớp với đuôi ." + ext);
        }

        checkQuota(roomId, file.getSize());                        // chống một phòng chiếm hết ổ đĩa

        String id = UUID.randomUUID().toString();
        String storedName = id + "." + ext;                      // ext đã nằm trong danh sách trắng
        Path target = baseDir.resolve(storedName).normalize();
        if (!target.startsWith(baseDir)) {
            throw new InvalidRoomRequestException("Tên file không hợp lệ");
        }
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Không lưu được file", e);
        }

        StoredFile stored = new StoredFile(
                id, roomId, displayName(file.getOriginalFilename(), ext), file.getSize(),
                image ? IMAGE : FILE, storedName,
                image ? IMAGE_TYPES.get(ext) : FILE_TYPES.get(ext));
        try {
            jdbc.update("""
                    INSERT INTO chat_files (id, room_id, name, size, kind, stored_name, content_type, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    stored.id(), stored.roomId(), stored.name(), stored.size(), stored.kind(),
                    stored.storedName(), stored.contentType(), OffsetDateTime.now(ZoneOffset.UTC));
        } catch (RuntimeException e) {
            try { Files.deleteIfExists(target); } catch (IOException ignored) { /* bỏ qua */ }
            throw e;
        }
        return stored;
    }

    public Optional<StoredFile> find(String id) {
        if (id == null || id.length() > 36) {
            return Optional.empty();
        }
        List<StoredFile> found = jdbc.query("""
                SELECT id, room_id, name, size, kind, stored_name, content_type
                FROM chat_files WHERE id = ?
                """,
                (rs, i) -> new StoredFile(rs.getString("id"), rs.getString("room_id"), rs.getString("name"),
                        rs.getLong("size"), rs.getString("kind"), rs.getString("stored_name"),
                        rs.getString("content_type")),
                id);
        return found.stream().findFirst();
    }

    public Path pathOf(StoredFile f) {
        return baseDir.resolve(f.storedName());
    }

    /* ---------- giới hạn theo phòng ---------- */

    private void checkQuota(String roomId, long size) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT COUNT(*) AS cnt, COALESCE(SUM(size), 0) AS total FROM chat_files WHERE room_id = ?",
                roomId);
        long count = ((Number) row.get("cnt")).longValue();
        long total = ((Number) row.get("total")).longValue();
        if (count >= MAX_FILES_PER_ROOM || total + size > MAX_BYTES_PER_ROOM) {
            throw new InvalidRoomRequestException("Phòng đã đạt giới hạn file ("
                    + MAX_FILES_PER_ROOM + " file hoặc " + (MAX_BYTES_PER_ROOM / 1024 / 1024) + " MB)");
        }
    }

    /* ---------- hàm phụ ---------- */

    /** Bỏ đường dẫn, ký tự điều khiển; chỉ giữ phần tên file. */
    private static String cleanName(String original) {
        String n = (original == null) ? "" : original.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
        return n.isEmpty() ? "file" : n;
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Tên hiển thị cho người dùng (cắt ngắn nhưng giữ đuôi file). */
    private static String displayName(String original, String ext) {
        String n = cleanName(original);
        if (n.length() <= MAX_DISPLAY_NAME) return n;
        int keep = Math.max(1, MAX_DISPLAY_NAME - ext.length() - 1);
        return n.substring(0, keep) + "." + ext;
    }

    private static boolean matchesSignature(String ext, byte[] h) {
        return switch (ext) {
            case "png" -> startsWith(h, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "jpg", "jpeg" -> startsWith(h, 0xFF, 0xD8, 0xFF);
            case "gif" -> startsWith(h, 'G', 'I', 'F', '8');
            case "webp" -> startsWith(h, 'R', 'I', 'F', 'F')
                    && h.length >= 12 && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
            case "pdf" -> startsWith(h, '%', 'P', 'D', 'F');
            case "docx", "xlsx", "pptx", "zip" -> startsWith(h, 0x50, 0x4B, 0x03, 0x04);
            case "txt" -> noNullByte(h);
            default -> false;
        };
    }

    private static boolean startsWith(byte[] h, int... expected) {
        if (h.length < expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if ((h[i] & 0xFF) != expected[i]) return false;
        }
        return true;
    }

    private static boolean noNullByte(byte[] h) {
        for (byte b : h) {
            if (b == 0) return false;
        }
        return true;
    }
}
