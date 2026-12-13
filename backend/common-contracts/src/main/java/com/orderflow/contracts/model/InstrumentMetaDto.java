package com.orderflow.contracts.model;

public record InstrumentMetaDto(
        InstrumentKey symbol,
        String displayName,
        String exchangeSegment,
        String spotSegment,
        int maxDepthLevels,
        int lotSize,
        double tickSize
) {}
