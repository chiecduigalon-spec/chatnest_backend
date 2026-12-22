package com.chatnest.chat.config;

import com.chatnest.chat.websocket.ChatWebSocketHandler;
import com.chatnest.chat.websocket.RoomHandShakeInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatHandler;
    private final RoomHandShakeInterceptor roomHandShakeInterceptor;
    private final ChatProperties props;

    public WebSocketConfig(ChatWebSocketHandler chatHandler, RoomHandShakeInterceptor roomHandShakeInterceptor, ChatProperties props) {
        this.chatHandler = chatHandler;
        this.roomHandShakeInterceptor = roomHandShakeInterceptor;
        this.props = props;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // setAllowedOriginPatterns (thay cho setAllowedOrigins) cho phép dùng dấu * trong danh sách,
        // ví dụ "https://*.trycloudflare.com" để nhận địa chỉ đường hầm thay đổi mỗi lần chạy.
        registry.addHandler(chatHandler, props.websocket().path())
                .addInterceptors(roomHandShakeInterceptor)
                .setAllowedOriginPatterns(props.websocket().allowedOrigins());
    }

    @Bean
    public ServletServerContainerFactoryBean webSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(props.websocket().maxTextMessageSize());
        container.setMaxSessionIdleTimeout(props.websocket().idleTimeoutSeconds()*1000L);
        return container;
    }

}
