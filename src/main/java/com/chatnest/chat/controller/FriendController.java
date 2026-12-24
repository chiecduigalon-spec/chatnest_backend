package com.chatnest.chat.controller;

import com.chatnest.chat.exception.UnauthorizedException;
import com.chatnest.chat.model.Principal;
import com.chatnest.chat.security.PrincipalResolver;
import com.chatnest.chat.service.FriendService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Kết bạn (cần đăng nhập bằng tài khoản, khách không dùng được).
 *   GET    /api/friends                         danh sách bạn + lời mời đến + lời mời đã gửi
 *   GET    /api/friends/summary                 {incoming: số lời mời đang chờ} (dùng cho huy hiệu)
 *   GET    /api/friends/search?q=               tìm người dùng
 *   POST   /api/friends/requests                {username} gửi lời mời
 *   POST   /api/friends/requests/{id}/accept    chấp nhận
 *   POST   /api/friends/requests/{id}/decline   từ chối
 *   DELETE /api/friends/requests/{id}           hủy lời mời đã gửi
 *   DELETE /api/friends/{userId}                hủy kết bạn
 */
@RestController
@RequestMapping("/api/friends")
public class FriendController {

    public record SendRequest(@NotBlank @Size(max = 20) String username) {}

    private final FriendService friends;
    private final PrincipalResolver principalResolver;

    public FriendController(FriendService friends, PrincipalResolver principalResolver) {
        this.friends = friends;
        this.principalResolver = principalResolver;
    }

    @GetMapping
    public FriendService.Overview overview(HttpServletRequest http) {
        return friends.overview(me(http));
    }

    @GetMapping("/summary")
    public Map<String, Object> summary(HttpServletRequest http) {
        return Map.of("incoming", friends.incomingCount(me(http)));
    }

    @GetMapping("/search")
    public List<FriendService.SearchDto> search(@RequestParam(name = "q", defaultValue = "") String q,
                                                HttpServletRequest http) {
        return friends.search(me(http), q);
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> send(@Valid @RequestBody SendRequest body, HttpServletRequest http) {
        return Map.of("status", friends.sendRequest(me(http), body.username()));
    }

    @PostMapping("/requests/{id}/accept")
    public Map<String, Object> accept(@PathVariable long id, HttpServletRequest http) {
        friends.respond(me(http), id, true);
        return Map.of("status", "ACCEPTED");
    }

    @PostMapping("/requests/{id}/decline")
    public Map<String, Object> decline(@PathVariable long id, HttpServletRequest http) {
        friends.respond(me(http), id, false);
        return Map.of("status", "DECLINED");
    }

    @DeleteMapping("/requests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable long id, HttpServletRequest http) {
        friends.cancel(me(http), id);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfriend(@PathVariable String userId, HttpServletRequest http) {
        friends.unfriend(me(http), userId);
    }

    /** Lấy id tài khoản từ token. Khách (không có token) bị từ chối. */
    private String me(HttpServletRequest http) {
        Principal p = principalResolver.require(http);
        String id = p.id();
        if (id == null || !id.startsWith("u_")) {
            throw new UnauthorizedException("Cần đăng nhập bằng tài khoản để dùng tính năng bạn bè");
        }
        return id.substring(2);
    }
}
