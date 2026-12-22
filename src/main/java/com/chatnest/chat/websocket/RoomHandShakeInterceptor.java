package com.chatnest.chat.websocket;

import com.chatnest.chat.service.TicketService;
import com.chatnest.chat.util.ClientIpResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;

@Component
//Trình ngắt kết nối trong phòng
public class RoomHandShakeInterceptor implements HandshakeInterceptor {
    private final Logger log = LoggerFactory.getLogger(RoomHandShakeInterceptor.class);

    private final TicketService ticketService;

    public RoomHandShakeInterceptor(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Map<String, Object> attributes){
        String path = request.getURI().getPath();
        String roomId = path.substring(path.lastIndexOf('/') + 1);
        String token = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams().getFirst("ticket");

         log.warn("Handshake: roomId={} token={} query={}", roomId, token, request.getURI().getQuery());   // THÊM

        Optional<TicketService.Ticket> ticket = ticketService.getTicket(token, roomId);
        if(ticket.isEmpty()){
             log.warn("Vé bị từ chối cho phòng {}", roomId); 
            response.setStatusCode(HttpStatus.FORBIDDEN); // 403 mã trạng thái HTTP cho biết máy chủ đã nhận và hiểu yêu cầu nhưng từ chối cho phép truy cập tài nguyên đó
            return false;
        }

        attributes.put("roomId", roomId);
        attributes.put("ticket", token);
        attributes.put("nickname", ticket.get().nickname());
        if(request instanceof ServletServerHttpRequest servletRequest){
            attributes.put("clientIp", ClientIpResolver.getClientIp(servletRequest.getServletRequest()));
        }

        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {}
}
