package com.orderflow.contracts.events;

import com.orderflow.contracts.model.InstrumentKey;

public record InstrumentSummaryDto(
        InstrumentKey symbol,
        String displayName,
        String exchangeSegment,
        int maxDepthLevels,
        double spotPrice,
        double totalNetCr,
        double whaleFlowCr,
        double velocity3sCr,
        long cvd,
        long timestampMs
) {}
