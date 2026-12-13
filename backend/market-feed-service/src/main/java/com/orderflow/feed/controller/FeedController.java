package com.orderflow.feed.controller;

import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import com.orderflow.feed.dhan.DhanWebSocketManager;
import com.orderflow.feed.simulator.RealisticMarketSimulator;
import jakarta.annotation.PostConstruct;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feed")
public class FeedController {

    public record ModeRequest(String mode) {}
    public record CredentialsRequest(String clientId, String accessToken) {}
    public record SubscribeRequest(
            InstrumentKey symbol,
            OptionType optionType,
            String label,
            String exchangeSegment,
            int segmentCode,
            String securityId
    ) {}

    private final DhanWebSocketManager dhanManager;
    private final RealisticMarketSimulator simulator;
    private final AtomicReference<String> activeMode = new AtomicReference<>("SIMULATOR");

    @Value("${dhan.mode:SIMULATOR}")
    private String configuredMode;

    public FeedController(DhanWebSocketManager dhanManager, RealisticMarketSimulator simulator) {
        this.dhanManager = dhanManager;
        this.simulator = simulator;
    }

    @PostConstruct
    public void init() {
        switchMode(configuredMode);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "mode", activeMode.get(),
                "simulatorRunning", simulator.isRunning(),
                "dhanConnected", dhanManager.isConnected(),
                "twentyDepthConnected", dhanManager.isTwentyDepthConnected(),
                "hasCredentials", dhanManager.hasCredentials()
        );
    }

    @PostMapping("/dhan/subscribe")
    public Map<String, Object> subscribeContract(@RequestBody SubscribeRequest req) {
        dhanManager.subscribeOptionContract(
                req.symbol(),
                req.optionType(),
                req.label(),
                req.exchangeSegment(),
                req.segmentCode(),
                req.securityId());
        return Map.of("subscribed", req.securityId(), "symbol", req.symbol());
    }

    @PostMapping("/mode")
    public Map<String, Object> changeMode(@RequestBody ModeRequest request) {
        switchMode(request.mode());
        return status();
    }

    @PostMapping("/dhan/credentials")
    public Map<String, Object> setCredentials(@RequestBody CredentialsRequest request) {
        dhanManager.configureCredentials(request.clientId(), request.accessToken());
        if ("LIVE".equalsIgnoreCase(activeMode.get())) {
            dhanManager.stop();
            dhanManager.start();
        }
        return status();
    }

    private void switchMode(String targetMode) {
        String normalized = "LIVE".equalsIgnoreCase(targetMode) ? "LIVE" : "SIMULATOR";
        activeMode.set(normalized);
        if ("LIVE".equals(normalized)) {
            simulator.stop();
            dhanManager.start();
        } else {
            dhanManager.stop();
            simulator.start();
        }
    }
}
