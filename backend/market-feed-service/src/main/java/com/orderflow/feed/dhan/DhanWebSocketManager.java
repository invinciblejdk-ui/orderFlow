package com.orderflow.feed.dhan;

import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.model.DepthLevel;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import com.orderflow.feed.publisher.TickPublisher;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Manages resilient DhanHQ v2 WebSocket connections:
 * 1) Standard Market Feed (IDX_I spot + Quote/Full packets)
 * 2) 20-Level Market Depth Feed (twentydepth binary Bid/Ask packets)
 */
@Component
public class DhanWebSocketManager {

    private static final Logger log = LoggerFactory.getLogger(DhanWebSocketManager.class);

    private final DhanBinaryDecoder decoder;
    private final SecurityMappingRegistry registry;
    private final TickPublisher publisher;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private final AtomicBoolean active = new AtomicBoolean(false);
    private final AtomicBoolean standardConnected = new AtomicBoolean(false);
    private final AtomicBoolean depthConnected = new AtomicBoolean(false);
    private final AtomicInteger reconnectAttempt = new AtomicInteger(0);
    private final AtomicReference<String> clientId = new AtomicReference<>("");
    private final AtomicReference<String> accessToken = new AtomicReference<>("");
    private final AtomicReference<WebSocket> standardSocket = new AtomicReference<>();
    private final AtomicReference<WebSocket> depthSocket = new AtomicReference<>();

    // Merges separate Bid (41) and Ask (51) 20-level packets + latest Spot per InstrumentKey
    private final Map<InstrumentKey, Double> latestSpots = new EnumMap<>(InstrumentKey.class);
    private final Map<InstrumentKey, List<DepthLevel>> latest20Bids = new ConcurrentHashMap<>();
    private final Map<InstrumentKey, List<DepthLevel>> latest20Asks = new ConcurrentHashMap<>();

    @Value("${dhan.standardFeedUrl:wss://api-feed.dhan.co?version=2}")
    private String standardFeedUrl;

    @Value("${dhan.twentyDepthFeedUrl:wss://depth-api-feed.dhan.co/twentydepth}")
    private String twentyDepthFeedUrl;

    public DhanWebSocketManager(
            DhanBinaryDecoder decoder,
            SecurityMappingRegistry registry,
            TickPublisher publisher) {
        this.decoder = decoder;
        this.registry = registry;
        this.publisher = publisher;
    }

    public void configureCredentials(String dhanClientId, String dhanAccessToken) {
        this.clientId.set(dhanClientId == null ? "" : dhanClientId.trim());
        this.accessToken.set(dhanAccessToken == null ? "" : dhanAccessToken.trim());
    }

    public boolean hasCredentials() {
        return !clientId.get().isBlank() && !accessToken.get().isBlank();
    }

    public void start() {
        if (!hasCredentials()) {
            log.warn("Dhan credentials missing; live feed remains paused until credentials are configured.");
            return;
        }
        active.set(true);
        connectStandard();
        connectTwentyDepth();
    }

    public void stop() {
        active.set(false);
        standardConnected.set(false);
        depthConnected.set(false);
        closeSocket(standardSocket.getAndSet(null));
        closeSocket(depthSocket.getAndSet(null));
    }

    public boolean isConnected() {
        return standardConnected.get() || depthConnected.get();
    }

    public boolean isTwentyDepthConnected() {
        return depthConnected.get();
    }

    public void subscribeOptionContract(
            InstrumentKey symbol,
            OptionType optionType,
            String label,
            String exchangeSegment,
            int segmentCode,
            String securityId) {
        registry.register(symbol, optionType, label, segmentCode, securityId);

        WebSocket std = standardSocket.get();
        if (std != null && standardConnected.get()) {
            std.sendText(buildSubscriptionJson(21, exchangeSegment, securityId), true);
        }
        WebSocket depth = depthSocket.get();
        if (depth != null && depthConnected.get() && "NSE_FNO".equalsIgnoreCase(exchangeSegment)) {
            depth.sendText(buildSubscriptionJson(23, exchangeSegment, securityId), true);
        }
    }

    private void connectStandard() {
        if (!active.get()) {
            return;
        }
        String url = standardFeedUrl
                + "&token=" + accessToken.get()
                + "&clientId=" + clientId.get()
                + "&authType=2";

        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create(url), new WebSocket.Listener() {
                    private final ByteArrayOutputStream frameBuffer = new ByteArrayOutputStream();

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        standardSocket.set(webSocket);
                        standardConnected.set(true);
                        reconnectAttempt.set(0);
                        log.info("Connected to DhanHQ Standard Market Feed v2.");
                        webSocket.sendText(defaultSpotSubscriptionPayload(), true);
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
                        byte[] chunk = new byte[data.remaining()];
                        data.get(chunk);
                        frameBuffer.writeBytes(chunk);
                        if (last) {
                            ByteBuffer full = ByteBuffer.wrap(frameBuffer.toByteArray());
                            frameBuffer.reset();
                            decoder.decodeStandardPacket(full, registry).ifPresent(ev -> {
                                if (ev.spotPrice() > 0) {
                                    latestSpots.put(ev.symbol(), ev.spotPrice());
                                }
                                publisher.publish(ev);
                            });
                        }
                        webSocket.request(1);
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        standardConnected.set(false);
                        scheduleReconnect();
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        standardConnected.set(false);
                        scheduleReconnect();
                    }
                });
    }

    private void connectTwentyDepth() {
        if (!active.get()) {
            return;
        }
        String url = twentyDepthFeedUrl
                + "?token=" + accessToken.get()
                + "&clientId=" + clientId.get()
                + "&authType=2";

        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create(url), new WebSocket.Listener() {
                    private final ByteArrayOutputStream frameBuffer = new ByteArrayOutputStream();

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        depthSocket.set(webSocket);
                        depthConnected.set(true);
                        log.info("Connected to DhanHQ 20-Level Market Depth Feed.");
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
                        byte[] chunk = new byte[data.remaining()];
                        data.get(chunk);
                        frameBuffer.writeBytes(chunk);
                        if (last) {
                            ByteBuffer full = ByteBuffer.wrap(frameBuffer.toByteArray());
                            frameBuffer.reset();
                            decoder.decodeTwentyDepthPacket(full, registry).ifPresent(pkt -> {
                                if (pkt.isBidSide()) {
                                    latest20Bids.put(pkt.symbol(), pkt.levels());
                                } else {
                                    latest20Asks.put(pkt.symbol(), pkt.levels());
                                }
                                List<DepthLevel> bids = latest20Bids.getOrDefault(pkt.symbol(), List.of());
                                List<DepthLevel> asks = latest20Asks.getOrDefault(pkt.symbol(), List.of());
                                double bestBid = bids.isEmpty() ? 0.0 : bids.get(0).price();
                                double bestAsk = asks.isEmpty() ? 0.0 : asks.get(0).price();
                                double spot = latestSpots.getOrDefault(pkt.symbol(), pkt.symbol().getReferenceSpot());

                                publisher.publish(new MarketTickEvent(
                                        pkt.symbol(), System.currentTimeMillis(), OptionType.FUT,
                                        pkt.label(), spot, bestBid > 0 ? bestBid : bestAsk,
                                        0L, bestBid, bestAsk, 0L, bids, asks));
                            });
                        }
                        webSocket.request(1);
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        depthConnected.set(false);
                        scheduleReconnect();
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        depthConnected.set(false);
                        scheduleReconnect();
                    }
                });
    }

    private void closeSocket(WebSocket ws) {
        if (ws != null) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "Mode switched");
        }
    }

    private void scheduleReconnect() {
        if (!active.get()) {
            return;
        }
        int attempt = reconnectAttempt.incrementAndGet();
        long delayMs = Math.min(30_000L, 1000L * (1L << Math.min(attempt, 5)));
        scheduler.schedule(() -> {
            if (!standardConnected.get()) {
                connectStandard();
            }
            if (!depthConnected.get()) {
                connectTwentyDepth();
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    private String buildSubscriptionJson(int requestCode, String segment, String securityId) {
        return """
                {
                  "RequestCode": %d,
                  "InstrumentCount": 1,
                  "InstrumentList": [
                    {"ExchangeSegment": "%s", "SecurityId": "%s"}
                  ]
                }
                """.formatted(requestCode, segment, securityId);
    }

    private String defaultSpotSubscriptionPayload() {
        return """
                {
                  "RequestCode": 15,
                  "InstrumentCount": 5,
                  "InstrumentList": [
                    {"ExchangeSegment": "IDX_I", "SecurityId": "13"},
                    {"ExchangeSegment": "IDX_I", "SecurityId": "25"},
                    {"ExchangeSegment": "IDX_I", "SecurityId": "27"},
                    {"ExchangeSegment": "IDX_I", "SecurityId": "51"},
                    {"ExchangeSegment": "IDX_I", "SecurityId": "69"}
                  ]
                }
                """;
    }
}
