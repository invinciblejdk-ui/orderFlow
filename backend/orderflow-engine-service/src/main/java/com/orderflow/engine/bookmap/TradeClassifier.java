package com.orderflow.engine.bookmap;

import com.orderflow.contracts.model.AggressorSide;

/**
 * Classifies executed trades into Aggressive Buyer vs Aggressive Seller
 * using the Quote Rule with Tick Rule fallback.
 */
public class TradeClassifier {

    private double lastTradePrice = 0.0;
    private AggressorSide lastSide = AggressorSide.BUY;

    public AggressorSide classify(double tradePrice, double bestBid, double bestAsk) {
        AggressorSide side;
        if (bestAsk > 0 && tradePrice >= bestAsk) {
            side = AggressorSide.BUY;
        } else if (bestBid > 0 && tradePrice <= bestBid) {
            side = AggressorSide.SELL;
        } else if (lastTradePrice > 0 && tradePrice > lastTradePrice) {
            side = AggressorSide.BUY;
        } else if (lastTradePrice > 0 && tradePrice < lastTradePrice) {
            side = AggressorSide.SELL;
        } else {
            side = lastSide;
        }
        lastTradePrice = tradePrice;
        lastSide = side;
        return side;
    }
}
