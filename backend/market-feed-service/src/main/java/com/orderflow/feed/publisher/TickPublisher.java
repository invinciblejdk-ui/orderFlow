package com.orderflow.feed.publisher;

import com.orderflow.contracts.events.MarketTickEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/**
 * Fan-out publisher distributing decoded ticks to internal WebSocket subscribers
 * (such as orderflow-engine-service).
 */
@Component
public class TickPublisher {

    private final List<Consumer<MarketTickEvent>> listeners = new CopyOnWriteArrayList<>();

    public void addListener(Consumer<MarketTickEvent> listener) {
        listeners.add(listener);
    }

    public void removeListener(Consumer<MarketTickEvent> listener) {
        listeners.remove(listener);
    }

    public void publish(MarketTickEvent event) {
        for (Consumer<MarketTickEvent> listener : listeners) {
            listener.accept(event);
        }
    }
}
