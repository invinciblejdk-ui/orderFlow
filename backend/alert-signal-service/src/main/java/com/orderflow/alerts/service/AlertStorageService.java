package com.orderflow.alerts.service;

import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.model.InstrumentKey;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class AlertStorageService {

    private static final int MAX_ALERTS = 500;
    private final Deque<AlertEvent> alerts = new ArrayDeque<>();

    public void record(AlertEvent event) {
        if (event == null) {
            return;
        }
        synchronized (alerts) {
            alerts.addFirst(event);
            if (alerts.size() > MAX_ALERTS) {
                alerts.removeLast();
            }
        }
    }

    public List<AlertEvent> list(InstrumentKey symbol, int limit) {
        int capped = Math.max(1, Math.min(limit, MAX_ALERTS));
        synchronized (alerts) {
            return alerts.stream()
                    .filter(a -> symbol == null || a.symbol() == symbol)
                    .limit(capped)
                    .toList();
        }
    }

    public void clear() {
        synchronized (alerts) {
            alerts.clear();
        }
    }
}
