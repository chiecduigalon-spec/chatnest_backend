package com.chatnest.chat.service;

import com.chatnest.chat.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);
    private static final Duration TTL = Duration.ofSeconds(30); //Time to live

    public record Ticket(String roomId, String userId, String nickname, Instant expiresAt){}

    public final Map<String, Ticket> tickets = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final RoomService roomService;

    public TicketService(RoomService roomService) {
        this.roomService = roomService;
    }

    /**Phát vé sau khi join thành công**/
    public String issue(String roomId, String userId, String nickname){
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tickets.put(token, new Ticket(roomId, userId, nickname, Instant.now().plus(TTL)));
        return token;
    }

    /**Kiểm tra vé hợp lệ, không xóa vé**/
    public Optional<Ticket> getTicket(String token, String roomId){
        if (token == null || token.isBlank()) return Optional.empty();
        Ticket ticket = tickets.get(token);
        if(ticket == null ||!ticket.roomId.equals(roomId) || Instant.now().isAfter(ticket.expiresAt())) return Optional.empty();
        return Optional.of(ticket);
    }
    /**Kiểm tra và đổi vé lấy kết nối, đảm bảo dùng một lần**/
    public Optional<Ticket> consumeTicket(String token, String roomId){
        return getTicket(token, roomId).filter(t -> tickets.remove(token, t));
    }

    /** Thời hạn sử dụng vé 10s**/
    @Scheduled(fixedRate = 10_000)
    public void releaseExpired() {
        Instant now = Instant.now();
        tickets.forEach((token, ticket) -> {
            if (now.isAfter(ticket.expiresAt()) && tickets.remove(token, ticket)) {
                try {
                    roomService.leaveRoom(ticket.roomId(), ticket.nickname());
                    log.info("Vé hết hạn, trả chỗ '{}' ở phòng {}", ticket.nickname, ticket.roomId);
                } catch (NotFoundException ignored) {
                }
            }
        });
    }
}
