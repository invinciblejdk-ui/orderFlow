package com.orderflow.contracts.events;

import com.orderflow.contracts.model.DepthLevel;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import java.util.List;

/**
 * Normalized tick / depth / trade event emitted by market-feed-service
 * (either from DhanHQ binary packets or the 7-instrument simulator).
 */
public record MarketTickEvent(
        InstrumentKey symbol,
        long timestampMs,
        OptionType instrumentType,
        String contractLabel,
        double spotPrice,
        double tradePrice,
        long tradeQty,
        double bestBid,
        double bestAsk,
        long openInterest,
        List<DepthLevel> bids,
        List<DepthLevel> asks
) {}
