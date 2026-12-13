package com.orderflow.engine.context;

import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.events.InstrumentSummaryDto;
import com.orderflow.contracts.events.MarketFrame;
import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.events.SymbolSnapshotResponse;
import com.orderflow.contracts.model.EngineConfigDto;
import com.orderflow.contracts.model.InstrumentKey;
import jakarta.annotation.PreDestroy;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Owns 7 isolated InstrumentContext pipelines and coordinates config sync + alert forwarding.
 */
@Service
public class InstrumentContextManager {

    private static final Logger log = LoggerFactory.getLogger(InstrumentContextManager.class);

    private final Map<InstrumentKey, InstrumentContext> contexts = new EnumMap<>(InstrumentKey.class);
    private final AtomicReference<EngineConfigDto> activeConfig =
            new AtomicReference<>(EngineConfigDto.defaults());
    private final List<Consumer<MarketFrame>> frameListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<AlertEvent>> alertListeners = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService syncScheduler = Executors.newSingleThreadScheduledExecutor();

    private final DiscoveryClient discoveryClient;
    private final RestClient restClient = RestClient.create();

    @Value("${services.configFallbackUrl:http://localhost:8084}")
    private String configFallbackUrl;

    @Value("${services.alertFallbackUrl:http://localhost:8083}")
    private String alertFallbackUrl;

    public InstrumentContextManager(DiscoveryClient discoveryClient) {
        this.discoveryClient = discoveryClient;
        for (InstrumentKey key : InstrumentKey.values()) {
            contexts.put(key, new InstrumentContext(key));
        }
        syncScheduler.scheduleAtFixedRate(this::pollConfigService, 1, 5, TimeUnit.SECONDS);
    }

    public void onIncomingTick(MarketTickEvent event) {
        if (event == null || event.symbol() == null) {
            return;
        }
        InstrumentContext ctx = contexts.get(event.symbol());
        if (ctx != null) {
            ctx.submitTick(event, activeConfig.get(), this::dispatchFrame, this::dispatchAlert);
        }
    }

    public SymbolSnapshotResponse getSnapshot(InstrumentKey symbol) {
        return contexts.get(symbol).snapshot();
    }

    public List<InstrumentSummaryDto> getAllSummaries() {
        return Arrays.stream(InstrumentKey.values())
                .map(k -> contexts.get(k).summary())
                .toList();
    }

    public void addFrameListener(Consumer<MarketFrame> listener) {
        frameListeners.add(listener);
    }

    public void addAlertListener(Consumer<AlertEvent> listener) {
        alertListeners.add(listener);
    }

    private void dispatchFrame(MarketFrame frame) {
        for (Consumer<MarketFrame> listener : frameListeners) {
            listener.accept(frame);
        }
    }

    private void dispatchAlert(AlertEvent alert) {
        for (Consumer<AlertEvent> listener : alertListeners) {
            listener.accept(alert);
        }
        forwardAlertToAlertService(alert);
    }

    private void pollConfigService() {
        try {
            String baseUrl = resolveServiceUrl("config-instrument-service", configFallbackUrl);
            EngineConfigDto fetched = restClient.get()
                    .uri(baseUrl + "/api/config")
                    .retrieve()
                    .body(EngineConfigDto.class);
            if (fetched != null) {
                activeConfig.set(fetched);
            }
        } catch (Exception ignored) {
            // Keep current config until config-instrument-service is reachable
        }
    }

    private void forwardAlertToAlertService(AlertEvent alert) {
        try {
            String baseUrl = resolveServiceUrl("alert-signal-service", alertFallbackUrl);
            restClient.post()
                    .uri(baseUrl + "/api/alerts")
                    .body(alert)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.debug("Alert forward skipped: {}", ex.getMessage());
        }
    }

    private String resolveServiceUrl(String serviceId, String fallback) {
        try {
            List<ServiceInstance> instances = discoveryClient.getInstances(serviceId);
            if (instances != null && !instances.isEmpty()) {
                return instances.get(0).getUri().toString();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    @PreDestroy
    public void shutdown() {
        syncScheduler.shutdownNow();
        contexts.values().forEach(InstrumentContext::shutdown);
    }
}
