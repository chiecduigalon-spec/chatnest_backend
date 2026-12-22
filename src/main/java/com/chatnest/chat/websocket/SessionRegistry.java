package com.chatnest.chat.websocket;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Kết nối Websocket theo phòng**/
@Component
public class SessionRegistry {

    //roomId -> sessionId -> session
    private final Map<String, Map<String, WebSocketSession>> rooms = new ConcurrentHashMap<>();

    public void addRoom(String roomId, WebSocketSession session){
        rooms.computeIfAbsent(roomId, k -> new ConcurrentHashMap<>()).put(session.getId(),session) ;
    }

    public void removeRoom(String roomId, String sessionId){
        Map<String, WebSocketSession> m = rooms.get(roomId);
        if(m != null){
            m.remove(sessionId);
            if(m.isEmpty()){
                rooms.remove(roomId, m);
            }
        }
    }

    // Mỗi phòng có một tập session riêng để không lẫn sang phòng khác
    public Collection<WebSocketSession> getSessions(String roomId){
        Map<String, WebSocketSession> m = rooms.get(roomId);
        return m == null ? List.of() : List.copyOf(m.values());
    }
}
