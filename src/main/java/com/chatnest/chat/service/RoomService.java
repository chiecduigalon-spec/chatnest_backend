/**$body=@{name="Phòng nói chuyện"; nickname="Huong"; maxSize = 2; password="2345HS"} | ConvertTo-Json
 * Invoke-RestMethod -Uri http://localhost:8080/api/rooms -Method Post -ContentType "application/json; charset=utf-8" -Body $body**/
package com.chatnest.chat.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chatnest.chat.config.ChatProperties;
import com.chatnest.chat.dto.request.CreateRoomRequest;
import com.chatnest.chat.dto.request.JoinRoomRequest;
import com.chatnest.chat.exception.InvalidPasswordException;
import com.chatnest.chat.exception.InvalidRoomRequestException;
import com.chatnest.chat.exception.NicknameTakenException;
import com.chatnest.chat.exception.NotFoundException;
import com.chatnest.chat.exception.RoomFullException;
import com.chatnest.chat.exception.TooManyRoomsException;
import com.chatnest.chat.model.Room;
import com.chatnest.chat.repository.RoomRepository;
import com.chatnest.chat.util.IdGenerator;

@Service
public class RoomService {

    private static final Logger log = LoggerFactory.getLogger(RoomService.class);

    private static final int MAX_ROOMS_TOTAL = 500;
    private static final int MAX_ROOMS_PER_IP = 5;

    private final RoomRepository roomRepository;
    private final ChatProperties props;
    private final PasswordEncoder passwordEncoder;

    //Lưu trạng thái hoạt động
    private final Map<String, Room> runTimeCache = new ConcurrentHashMap<>();

    public RoomService(RoomRepository roomRepository, ChatProperties props, PasswordEncoder passwordEncoder) {
        this.roomRepository = roomRepository;
        this.props = props;
        this.passwordEncoder = passwordEncoder;
    }

    /** Tạo phòng mới kiểm tra giới hạn phò **/
    @Transactional
    public synchronized Room createRoom(CreateRoomRequest request, String creatorId) {
        String name = request.name().trim();
        int maxNameLength = props.room().maxNameLength();

        if (name.isEmpty() || name.codePointCount(0, name.length()) > maxNameLength) {
            throw new InvalidRoomRequestException("Tên phòng phải dài từ 1 đến " + maxNameLength + " ký tự");
        }

        int maxSize = (request.maxSize() == null) ? props.room().maxSizeDefault() : request.maxSize();
        if (maxSize > props.room().maxSizeLimit()) {
            throw new InvalidRoomRequestException("Số người trong phòng không được vượt quá " + props.room().maxSizeLimit() + " người");
        }

        if (roomRepository.count() >= MAX_ROOMS_TOTAL) {
            throw new TooManyRoomsException("Hệ thống đầy");
        }

        if(roomRepository.countByCreatorId(creatorId) >= MAX_ROOMS_PER_IP) {
            throw new TooManyRoomsException("Một người chỉ được tạo tối đa " + MAX_ROOMS_PER_IP + " phòng cùng lúc");
        }

        String passwordHash = null;
        if (request.password() != null && !request.password().isBlank()) {
            passwordHash = passwordEncoder.encode(request.password());
        }

        String id;
        do {
            id = IdGenerator.newRoomId();
        } while (roomRepository.existsById(id)); // khóa chính

        String status = (passwordHash != null) ? "PRIVATE" : "PUBLIC";
        Room room = new Room(id, name, passwordHash, maxSize, status, request.nickname().trim(), creatorId);
        roomRepository.save(room);
        runTimeCache.put(id, room);

        log.info("Room {} has been created", id);
        return room;
    }

    public Room getRoom(String id) {
        Room cached = runTimeCache.get(id);
        if (cached != null) {
            return cached;
        }
        Room room = roomRepository.findById(id).orElseThrow(() -> new NotFoundException("Phòng có id " + id + " không tìm thấy"));
        runTimeCache.put(id, room);
        return room;
    }

    /**Danh sách phòng, phòng mới nhất lên đầu**/
    public List<Room> listRoom() {
        return roomRepository.findByOrderByCreatedAtDesc().stream()
            .map(r -> runTimeCache.getOrDefault(r.getId(), r))
            .toList();
    }

    public boolean checkPassword(Room room, String rawPassword) {
        if (!room.hasPassword()) {
            return true;
        }
        return rawPassword != null && passwordEncoder.matches(rawPassword, room.getPasswordHash());
    }

    /** tham gia phòng **/
    @Transactional
    public Room joinRoom(JoinRoomRequest request, String roomId) {
        Room room = getRoom(roomId);
        String nickname = request.nickname().trim();

        // Kiểm tra mật khẩu
        if(!checkPassword(room, request.password())) {
            log.warn("Sai mật khẩu phòng id ={} nickname={}", roomId, nickname);
            throw new InvalidPasswordException();
        }

        //Trùng tên và sức chứa không đủ
        Room.JoinStatus result= room.tryJoin(nickname);
        switch (result) {
            case NICKNAME_TAKEN -> throw  new NicknameTakenException(nickname);
            case FULL -> throw new RoomFullException();
            case OK -> log.info("'{}' đã vào phòng {} ({}/{})", nickname, roomId, room.memberCount(), room.getMaxSize());
        }

        return room;
    }

    /** Rời phòng **/
    @Transactional
    public void leaveRoom(String roomId, String nickname) {
        Room room = getRoom(roomId);
        if(room.leave(nickname)) {
            roomRepository.save(room);
            log.info("'{}' rời phòng {} ({}/{})", nickname, roomId, room.memberCount(), room.getMaxSize());
        }
    }

    /** Dọn phòng trống, phòng tạo sau 10 phút trống sẽ bị xóa**/
    @Scheduled(fixedDelay = 60_000)
    public void cleanupEmptyRoom() {
        Instant limit = Instant.now().minus(Duration.ofMinutes(props.room().emptyRoomTtlMinutes()));
        List<Room> expired = roomRepository.findByLastActiveAtBefore(limit);
        for(Room r: expired) {
            Room room = runTimeCache.getOrDefault(r.getId(), r);
            if(room.isEmpty()) {
                roomRepository.deleteById(room.getId());
                runTimeCache.remove(room.getId());
                log.info("Xóa phòng trống id={}", room.getId());
            }
        
        }
    }

    /** Ghép phòng ngẫu nhiên */
    public Optional<Room> findRandomgRoom(String excludeRoomId) {
        List<Room> candidates = runTimeCache.values().stream()
                .filter(Room::isMatchmaking)
                .filter(r -> !r.hasPassword())
                .filter(r -> r.memberCount() >0 && r.memberCount() < r.getMaxSize())
                .filter(r -> !r.getId().equals(excludeRoomId))
                .toList();
        if(candidates.isEmpty()) {
            return Optional.empty();
        }

        // Ưu tiên phòng ít người
        int min = candidates.stream().mapToInt(Room::memberCount).min().getAsInt();
        List<Room> best = candidates.stream().filter(r -> r.memberCount() == min).toList();
        return Optional.of(best.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(best.size())));
    }

    public Room createMatchRoom(String nickname, String creatorId) {
        Room r = createRoom(new CreateRoomRequest("Phòng ghép ngẫu nhiên", nickname, 2, null), creatorId);
        r.setMatchmaking(true);
        return r;
    }
}
