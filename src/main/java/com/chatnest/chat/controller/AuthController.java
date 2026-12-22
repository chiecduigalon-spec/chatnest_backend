/**function Send-Json($uri, $obj, $headers = @{}) {
 $bytes = [Text.Encoding]::UTF8.GetBytes(($obj | ConvertTo-Json))
 try {
 Invoke-RestMethod -Uri $uri -Method Post -ContentType "application/json; charset=utf-8" `
 -Headers $headers -Body $bytes
 } catch { "LOI: " + $_.ErrorDetails.Message }
 }

  # 1. Đăng ký
  $r = Send-Json http://localhost:8080/api/auth/register @{ username = "huong01"; password = "matkhau123" }
  $r
  $token = $r.token

  # 2. Dùng token lấy thông tin
 Invoke-RestMethod http://localhost:8080/api/auth/me -Headers @{ Authorization = "Bearer $token" }

 # 3. Đăng nhập lại
 Send-Json http://localhost:8080/api/auth/login @{ username = "HUONG01"; password = "matkhau123" }

 $r = Send-Json http://localhost:8080/api/auth/register @{ username = "HUONG01"; password = "matkhau123" }
 $r
 $token = $r.token*/

package com.chatnest.chat.controller;

import com.chatnest.chat.dto.request.LoginRequest;
import com.chatnest.chat.dto.request.RegisterRequest;
import com.chatnest.chat.dto.response.AuthResponse;
import com.chatnest.chat.dto.response.UserResponse;
import com.chatnest.chat.model.Principal;
import com.chatnest.chat.security.PrincipalResolver;
import com.chatnest.chat.service.AuthService;
import com.chatnest.chat.util.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final PrincipalResolver principalResolver;

    public AuthController(AuthService authService, PrincipalResolver principalResolver) {
        this.authService = authService;
        this.principalResolver = principalResolver;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, ClientIpResolver.getClientIp(http));
    }

    /** Kiểm tra token còn hiệu lực và lấy thông tin tài khoản. */
    @GetMapping("/me")
    public UserResponse me(HttpServletRequest http) {
        Principal p = principalResolver.require(http);// bỏ tiền tố "u_"
        String userId = p.id().substring(2);
        return authService.getUser(userId);
    }
}