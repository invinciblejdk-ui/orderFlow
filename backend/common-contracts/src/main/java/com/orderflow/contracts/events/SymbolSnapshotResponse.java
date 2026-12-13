package com.orderflow.contracts.events;

import com.orderflow.contracts.model.InstrumentKey;
import java.util.List;

public record SymbolSnapshotResponse(
        InstrumentKey symbol,
        MarketFrame latestFrame,
        List<FlowHistoryPoint> flowHistory,
        List<AlertEvent> recentAlerts
) {
    public record FlowHistoryPoint(
            long timestampMs,
            double totalNetCr,
            double whaleFlowCr,
            double spotPrice
    ) {}
}
