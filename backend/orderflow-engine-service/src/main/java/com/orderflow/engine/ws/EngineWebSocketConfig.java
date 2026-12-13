package com.orderflow.engine.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class EngineWebSocketConfig implements WebSocketConfigurer {

    private final MobileStreamWsHandler mobileStreamWsHandler;

    public EngineWebSocketConfig(MobileStreamWsHandler mobileStreamWsHandler) {
        this.mobileStreamWsHandler = mobileStreamWsHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(mobileStreamWsHandler, "/ws/stream").setAllowedOriginPatterns("*");
    }
}
