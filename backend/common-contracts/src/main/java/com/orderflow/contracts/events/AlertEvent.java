package com.orderflow.contracts.events;

import com.orderflow.contracts.model.InstrumentKey;

public record AlertEvent(
        String type,
        String id,
        InstrumentKey symbol,
        AlertType alertType,
        long timestampMs,
        double price,
        double flowCr,
        String message
) {
    public static AlertEvent create(
            String id,
            InstrumentKey symbol,
            AlertType alertType,
            long timestampMs,
            double price,
            double flowCr,
            String message) {
        return new AlertEvent("ALERT_EVENT", id, symbol, alertType, timestampMs, price, flowCr, message);
    }
}
