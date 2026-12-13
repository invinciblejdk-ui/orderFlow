package com.orderflow.engine.bookmap;

import com.orderflow.contracts.events.MarketFrame.DepthDiffSummary;
import com.orderflow.contracts.model.DepthLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks up to 20-level Bid/Ask Depth of Market, highlights institutional Liquidity Walls,
 * and infers L2 Add / Modify / Cancel activity between consecutive snapshots.
 */
public class OrderBookTracker {

    private List<DepthLevel> bids = List.of();
    private List<DepthLevel> asks = List.of();
    private final Map<Double, Long> prevBidMap = new HashMap<>();
    private final Map<Double, Long> prevAskMap = new HashMap<>();

    private DepthDiffSummary lastDiff = new DepthDiffSummary(0, 0, 0);
    private Double strongestBidWall = null;
    private Double strongestAskWall = null;

    public void update(
            List<DepthLevel> rawBids,
            List<DepthLevel> rawAsks,
            double wallMultiplier,
            double lastTradePrice,
            long lastTradeQty) {

        List<DepthLevel> taggedBids = tagWalls(rawBids, wallMultiplier);
        List<DepthLevel> taggedAsks = tagWalls(rawAsks, wallMultiplier);

        long added = 0;
        long modified = 0;
        long cancelled = 0;

        Map<Double, Long> nextBidMap = new HashMap<>();
        for (DepthLevel lvl : taggedBids) {
            nextBidMap.put(lvl.price(), lvl.qty());
            Long prev = prevBidMap.get(lvl.price());
            if (prev == null) {
                added += lvl.qty();
            } else if (lvl.qty() > prev) {
                modified += (lvl.qty() - prev);
            } else if (lvl.qty() < prev) {
                long reduction = prev - lvl.qty();
                long executedHere = (Double.compare(lvl.price(), lastTradePrice) == 0) ? lastTradeQty : 0L;
                cancelled += Math.max(0L, reduction - executedHere);
            }
        }
        for (Map.Entry<Double, Long> old : prevBidMap.entrySet()) {
            if (!nextBidMap.containsKey(old.getKey())) {
                cancelled += old.getValue();
            }
        }

        Map<Double, Long> nextAskMap = new HashMap<>();
        for (DepthLevel lvl : taggedAsks) {
            nextAskMap.put(lvl.price(), lvl.qty());
            Long prev = prevAskMap.get(lvl.price());
            if (prev == null) {
                added += lvl.qty();
            } else if (lvl.qty() > prev) {
                modified += (lvl.qty() - prev);
            } else if (lvl.qty() < prev) {
                long reduction = prev - lvl.qty();
                long executedHere = (Double.compare(lvl.price(), lastTradePrice) == 0) ? lastTradeQty : 0L;
                cancelled += Math.max(0L, reduction - executedHere);
            }
        }
        for (Map.Entry<Double, Long> old : prevAskMap.entrySet()) {
            if (!nextAskMap.containsKey(old.getKey())) {
                cancelled += old.getValue();
            }
        }

        prevBidMap.clear();
        prevBidMap.putAll(nextBidMap);
        prevAskMap.clear();
        prevAskMap.putAll(nextAskMap);

        this.bids = taggedBids;
        this.asks = taggedAsks;
        this.lastDiff = new DepthDiffSummary(added, modified, cancelled);
        this.strongestBidWall = findStrongestWall(taggedBids);
        this.strongestAskWall = findStrongestWall(taggedAsks);
    }

    private List<DepthLevel> tagWalls(List<DepthLevel> raw, double wallMultiplier) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        double avg = raw.stream().mapToLong(DepthLevel::qty).average().orElse(0.0);
        double threshold = Math.max(1.0, avg * wallMultiplier);
        List<DepthLevel> result = new ArrayList<>(raw.size());
        for (DepthLevel lvl : raw) {
            boolean wall = lvl.isWall() || lvl.qty() >= threshold;
            result.add(new DepthLevel(lvl.price(), lvl.qty(), lvl.orders(), wall));
        }
        return List.copyOf(result);
    }

    private Double findStrongestWall(List<DepthLevel> levels) {
        DepthLevel best = null;
        for (DepthLevel lvl : levels) {
            if (lvl.isWall() && (best == null || lvl.qty() > best.qty())) {
                best = lvl;
            }
        }
        return best != null ? best.price() : (levels.isEmpty() ? null : levels.get(0).price());
    }

    public List<DepthLevel> getBids() {
        return bids;
    }

    public List<DepthLevel> getAsks() {
        return asks;
    }

    public DepthDiffSummary getLastDiff() {
        return lastDiff;
    }

    public Double getStrongestBidWall() {
        return strongestBidWall;
    }

    public Double getStrongestAskWall() {
        return strongestAskWall;
    }
}
