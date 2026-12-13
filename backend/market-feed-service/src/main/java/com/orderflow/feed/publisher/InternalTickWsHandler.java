package com.orderflow.feed.publisher;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.contracts.events.MarketTickEvent;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Internal WebSocket endpoint (/internal/ticks) consumed by orderflow-engine-service.
 */
@Component
public class InternalTickWsHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final TickPublisher publisher;
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();
    private final Consumer<MarketTickEvent> fanoutListener;

    public InternalTickWsHandler(ObjectMapper objectMapper, TickPublisher publisher) {
        this.objectMapper = objectMapper;
        this.publisher = publisher;
        this.fanoutListener = this::broadcast;
        this.publisher.addListener(this.fanoutListener);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
    }

    private void broadcast(MarketTickEvent event) {
        if (sessions.isEmpty()) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(event);
            TextMessage msg = new TextMessage(json);
            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    synchronized (session) {
                        session.sendMessage(msg);
                    }
                }
            }
        } catch (IOException ignored) {
            // Closed or busy consumer session will be cleaned up on close callback
        }
    }
}
