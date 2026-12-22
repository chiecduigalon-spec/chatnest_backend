package com.chatnest.chat.controller;

import com.chatnest.chat.exception.InvalidRoomRequestException;
import com.chatnest.chat.exception.NotFoundException;
import com.chatnest.chat.exception.UnauthorizedException;
import com.chatnest.chat.model.Room;
import com.chatnest.chat.security.PrincipalResolver;
import com.chatnest.chat.service.FileStorageService;
import com.chatnest.chat.service.FileStorageService.StoredFile;
import com.chatnest.chat.service.RoomService;
import com.chatnest.chat.util.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tải lên và tải xuống file/ảnh trong phòng chat.
 *   POST /api/rooms/{roomId}/files   (multipart: trường "file" và "nickname") -> {id, name, size, kind}
 *   GET  /api/files/{id}             -> ảnh hiển thị trực tiếp, file khác bị ép tải về
 */
@RestController
public class FileController {

    private static final int MAX_UPLOADS_PER_MINUTE = 10;

    private final FileStorageService storage;
    private final RoomService roomService;
    private final PrincipalResolver principalResolver;
    private final Map<String, ArrayDeque<Long>> uploadHits = new ConcurrentHashMap<>();

    public FileController(FileStorageService storage, RoomService roomService,
                          PrincipalResolver principalResolver) {
        this.storage = storage;
        this.roomService = roomService;
        this.principalResolver = principalResolver;
    }

    @PostMapping("/api/rooms/{roomId}/files")
    public Map<String, Object> upload(@PathVariable String roomId,
                                      @RequestParam("file") MultipartFile file,
                                      @RequestParam(value = "nickname", required = false) String nicknameField,
                                      HttpServletRequest http) {
        // Nếu client gửi token đăng nhập thì token phải hợp lệ (sai token -> 401). Khách không có token vẫn được.
        principalResolver.resolvePrincipal(http);

        if (!allowUpload(ClientIpResolver.getClientIp(http))) {
            throw new InvalidRoomRequestException("Bạn tải lên quá nhanh, hãy thử lại sau ít phút");
        }

        // Phòng phải tồn tại và người tải lên phải đang là thành viên của phòng
        Room room = roomService.getRoom(roomId);
        String nickname = (nicknameField == null) ? "" : nicknameField.strip();
        boolean member = !nickname.isBlank()
                && room.getMembers().stream().anyMatch(m -> m.equalsIgnoreCase(nickname));
        if (!member) {
            throw new UnauthorizedException("Bạn chưa tham gia phòng này");
        }

        StoredFile f = storage.store(roomId, file);
        return Map.of("id", f.id(), "name", f.name(), "size", f.size(), "kind", f.kind());
    }

    @GetMapping("/api/files/{id}")
    public ResponseEntity<Resource> download(@PathVariable String id) {
        StoredFile f = storage.find(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy file"));

        ContentDisposition disposition = (FileStorageService.IMAGE.equals(f.kind())
                ? ContentDisposition.inline()
                : ContentDisposition.attachment())
                .filename(f.name(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.contentType()))
                .contentLength(f.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .body(new FileSystemResource(storage.pathOf(f)));
    }

    /* ---------- hàm phụ ---------- */

    /** Tối đa MAX_UPLOADS_PER_MINUTE lần tải lên mỗi phút cho mỗi IP. */
    private boolean allowUpload(String ip) {
        long now = System.currentTimeMillis();
        ArrayDeque<Long> hits = uploadHits.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty() && now - hits.peekFirst() > 60_000) {
                hits.pollFirst();
            }
            if (hits.size() >= MAX_UPLOADS_PER_MINUTE) {
                return false;
            }
            hits.addLast(now);
            return true;
        }
    }
}
