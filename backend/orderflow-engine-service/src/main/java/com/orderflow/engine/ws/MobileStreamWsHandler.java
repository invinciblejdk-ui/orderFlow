package com.orderflow.engine.ws;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.events.MarketFrame;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.engine.context.InstrumentContextManager;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Mobile-facing WebSocket stream (/ws/stream) routed through API Gateway.
 * Streams throttled MarketFrames for the session's subscribed InstrumentKey,
 * and pushes all AlertEvents immediately across instruments.
 */
@Component
public class MobileStreamWsHandler extends TextWebSocketHandler {

    private static final long MIN_FRAME_INTERVAL_MS = 65L; // ~15 Hz mobile-friendly cap

    private final ObjectMapper objectMapper;
    private final Map<WebSocketSession, InstrumentKey> subscriptions = new ConcurrentHashMap<>();
    private final Map<String, Long> lastSentMs = new ConcurrentHashMap<>();

    public MobileStreamWsHandler(
            ObjectMapper objectMapper,
            InstrumentContextManager contextManager) {
        this.objectMapper = objectMapper;
        contextManager.addFrameListener(this::onFrame);
        contextManager.addAlertListener(this::onAlert);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        subscriptions.put(session, InstrumentKey.NIFTY);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            JsonNode node = objectMapper.readTree(message.getPayload());
            if ("SUBSCRIBE".equalsIgnoreCase(node.path("type").asText())) {
                InstrumentKey key = InstrumentKey.valueOf(node.path("symbol").asText().toUpperCase());
                subscriptions.put(session, key);
                lastSentMs.remove(session.getId());
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        subscriptions.remove(session);
        lastSentMs.remove(session.getId());
    }

    private void onFrame(MarketFrame frame) {
        long now = System.currentTimeMillis();
        for (Map.Entry<WebSocketSession, InstrumentKey> entry : subscriptions.entrySet()) {
            WebSocketSession session = entry.getKey();
            if (!session.isOpen() || entry.getValue() != frame.symbol()) {
                continue;
            }
            Long prev = lastSentMs.getOrDefault(session.getId(), 0L);
            if (now - prev < MIN_FRAME_INTERVAL_MS) {
                continue;
            }
            lastSentMs.put(session.getId(), now);
            sendPayload(session, frame);
        }
    }

    private void onAlert(AlertEvent alert) {
        for (WebSocketSession session : subscriptions.keySet()) {
            if (session.isOpen()) {
                sendPayload(session, alert);
            }
        }
    }

    private void sendPayload(WebSocketSession session, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            synchronized (session) {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(json));
                }
            }
        } catch (IOException ignored) {
        }
    }
}
