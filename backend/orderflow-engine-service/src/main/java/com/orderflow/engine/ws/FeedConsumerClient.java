package com.orderflow.engine.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.engine.context.InstrumentContextManager;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Component;

/**
 * Consumes normalized MarketTickEvents from market-feed-service (/internal/ticks)
 * discovered via Eureka with automatic reconnection.
 */
@Component
public class FeedConsumerClient {

    private static final Logger log = LoggerFactory.getLogger(FeedConsumerClient.class);

    private final ObjectMapper objectMapper;
    private final InstrumentContextManager contextManager;
    private final DiscoveryClient discoveryClient;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicReference<WebSocket> socketRef = new AtomicReference<>();

    @Value("${services.feedFallbackWsUrl:ws://localhost:8085/internal/ticks}")
    private String feedFallbackWsUrl;

    public FeedConsumerClient(
            ObjectMapper objectMapper,
            InstrumentContextManager contextManager,
            DiscoveryClient discoveryClient) {
        this.objectMapper = objectMapper;
        this.contextManager = contextManager;
        this.discoveryClient = discoveryClient;
    }

    @PostConstruct
    public void start() {
        scheduler.schedule(this::connect, 1, TimeUnit.SECONDS);
    }

    private void connect() {
        if (!running.get()) {
            return;
        }
        String targetUrl = resolveFeedWsUrl();
        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create(targetUrl), new WebSocket.Listener() {
                    private final StringBuilder buffer = new StringBuilder();

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        socketRef.set(webSocket);
                        log.info("Connected to market-feed-service stream at {}", targetUrl);
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        buffer.append(data);
                        if (last) {
                            String json = buffer.toString();
                            buffer.setLength(0);
                            try {
                                MarketTickEvent tick = objectMapper.readValue(json, MarketTickEvent.class);
                                contextManager.onIncomingTick(tick);
                            } catch (Exception ignored) {
                            }
                        }
                        webSocket.request(1);
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        scheduleReconnect();
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        log.debug("Feed stream error ({}): retrying...", error.getMessage());
                        scheduleReconnect();
                    }
                })
                .exceptionally(ex -> {
                    scheduleReconnect();
                    return null;
                });
    }

    private String resolveFeedWsUrl() {
        try {
            List<ServiceInstance> instances = discoveryClient.getInstances("market-feed-service");
            if (instances != null && !instances.isEmpty()) {
                URI httpUri = instances.get(0).getUri();
                return "ws://" + httpUri.getHost() + ":" + httpUri.getPort() + "/internal/ticks";
            }
        } catch (Exception ignored) {
        }
        return feedFallbackWsUrl;
    }

    private void scheduleReconnect() {
        if (running.get()) {
            scheduler.schedule(this::connect, 2, TimeUnit.SECONDS);
        }
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        scheduler.shutdownNow();
        WebSocket ws = socketRef.getAndSet(null);
        if (ws != null) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "Shutdown");
        }
    }
}
