package com.chatnest.chat.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatnest.chat.dto.request.CreateRoomRequest;
import com.chatnest.chat.dto.request.JoinRoomRequest;
import com.chatnest.chat.dto.response.JoinRoomResponse;
import com.chatnest.chat.dto.response.RoomResponse;
import com.chatnest.chat.model.Room;
import com.chatnest.chat.service.RoomService;
import com.chatnest.chat.service.TicketService;
import com.chatnest.chat.util.ClientIpResolver;
import com.chatnest.chat.security.PrincipalResolver;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("api/rooms")

public class RoomController {

    private final RoomService roomService;
    private final TicketService ticketService;
    private final PrincipalResolver principalResolver;
    //constructor
    public RoomController(RoomService roomService, TicketService ticketService,
                          PrincipalResolver principalResolver) {
        this.roomService = roomService;
        this.ticketService = ticketService;
        this.principalResolver = principalResolver;
    }
    @PostMapping
    public ResponseEntity<RoomResponse> createRoom(@Valid @RequestBody CreateRoomRequest request, HttpServletRequest http) {
        String ip = ClientIpResolver.getClientIp(http);
        Room room = roomService.createRoom(request, ip);
        return ResponseEntity
                .created(URI.create("/api/rooms/" + room.getId()))
                .body(RoomResponse.from(room));
    }

    @PostMapping("/{roomId}/join")
    public JoinRoomResponse joinRoom(@PathVariable String roomId, @Valid @RequestBody JoinRoomRequest request, HttpServletRequest http) {
        // Đọc token từ header Authorization hoặc từ cookie
        String userId = principalResolver.require(http).id().substring(2);

        Room room = roomService.joinRoom(request, roomId);
        room.setOwner(request.nickname().trim(), userId);
        String ticket = ticketService.issue(room.getId(), userId, request.nickname().trim());
        return new JoinRoomResponse(RoomResponse.from(room), ticket);
    }

    @GetMapping("/{roomId}/members")
    public List<String> listMembers(@PathVariable String roomId) {
        return roomService.getRoom(roomId).memberList();
    }

    @GetMapping
    public List<RoomResponse> listRooms() {
        return roomService.listRoom().stream().map(RoomResponse::from).toList();
    }

    @GetMapping("/{roomId}")
    public RoomResponse getRoom(@PathVariable String roomId) {
        return RoomResponse.from(roomService.getRoom(roomId));
    }

    @DeleteMapping("/{roomId}/members/{nickname}")
    public ResponseEntity<Void> leaveRoom(@PathVariable String roomId, @PathVariable String nickname, HttpServletRequest http) {
        // Chỉ chính chủ mới được xóa nickname của mình khỏi phòng
        String userId = principalResolver.require(http).id().substring(2);
        if (!roomService.getRoom(roomId).isOwner(nickname, userId)) {
            throw new com.chatnest.chat.exception.ApiException(org.springframework.http.HttpStatus.FORBIDDEN,
                    "FORBIDDEN", "Bạn không được xóa người khác khỏi phòng");
        }
        roomService.leaveRoom(roomId, nickname);
        return ResponseEntity.noContent().build();
    }
}
