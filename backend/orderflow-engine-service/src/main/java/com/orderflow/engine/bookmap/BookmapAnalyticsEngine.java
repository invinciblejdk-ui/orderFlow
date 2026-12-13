package com.orderflow.engine.bookmap;

import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.events.AlertType;
import com.orderflow.contracts.events.MarketFrame.HeatmapCellDto;
import com.orderflow.contracts.events.MarketFrame.HeatmapColumnDto;
import com.orderflow.contracts.events.MarketFrame.TradePrintDto;
import com.orderflow.contracts.events.MarketFrame.VolumeBubbleDto;
import com.orderflow.contracts.events.MarketFrame.VolumeProfileBucketDto;
import com.orderflow.contracts.events.MarketFrame.VolumeProfileDto;
import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.model.AggressorSide;
import com.orderflow.contracts.model.DepthLevel;
import com.orderflow.contracts.model.InstrumentKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Core Bookmap-style analytics per isolated instrument:
 * - Cumulative Volume Delta (CVD)
 * - Volume Profile (POC, VAH, VAL)
 * - Liquidity Heatmap columns
 * - Volume Bubbles & Time & Sales (Tape)
 * - Microstructure Detectors (Large Order, Iceberg, Absorption, Liquidity Sweep)
 */
public class BookmapAnalyticsEngine {

    private static final int MAX_BUBBLES = 60;
    private static final int MAX_HEATMAP_COLS = 120;
    private static final int MAX_TAPE = 60;

    private final InstrumentKey symbol;
    private final TradeClassifier classifier = new TradeClassifier();

    private long cvd = 0L;
    private final TreeMap<Double, long[]> volumeByPrice = new TreeMap<>(); // [buyVol, sellVol]
    private final Deque<VolumeBubbleDto> bubbles = new ArrayDeque<>();
    private final Deque<HeatmapColumnDto> heatmap = new ArrayDeque<>();
    private final Deque<TradePrintDto> tape = new ArrayDeque<>();

    // Microstructure tracking state
    private final Map<Double, Deque<Long>> fillTimestampsAtSpot = new HashMap<>();
    private double prevSpot = 0.0;
    private long lastMicroAlertMs = 0L;

    public BookmapAnalyticsEngine(InstrumentKey symbol) {
        this.symbol = symbol;
    }

    public record TradeOutcome(
            AggressorSide side,
            double valueCr,
            boolean isWhale,
            List<AlertEvent> alerts
    ) {}

    public TradeOutcome onTick(
            MarketTickEvent tick,
            OrderBookTracker orderBook,
            double whaleThresholdCr) {

        List<AlertEvent> alerts = new ArrayList<>();
        AggressorSide side = classifier.classify(tick.tradePrice(), tick.bestBid(), tick.bestAsk());
        double valueCr = (tick.tradePrice() * tick.tradeQty()) / 10_000_000.0;
        boolean isWhale = valueCr >= whaleThresholdCr;
        boolean isLarge = valueCr >= Math.max(2.0, whaleThresholdCr * 0.25);

        if (tick.tradeQty() > 0) {
            cvd += (side == AggressorSide.BUY ? tick.tradeQty() : -tick.tradeQty());

            // Bucket spot price for Volume Profile
            double bucketStep = Math.max(symbol.getTickSize() * 10, symbol.getReferenceSpot() * 0.0005);
            double bucketPrice = Math.round(tick.spotPrice() / bucketStep) * bucketStep;
            long[] vols = volumeByPrice.computeIfAbsent(bucketPrice, k -> new long[2]);
            if (side == AggressorSide.BUY) {
                vols[0] += tick.tradeQty();
            } else {
                vols[1] += tick.tradeQty();
            }

            VolumeBubbleDto bubble = new VolumeBubbleDto(
                    tick.timestampMs(), tick.spotPrice(), tick.tradeQty(), valueCr, side, isWhale);
            bubbles.addLast(bubble);
            if (bubbles.size() > MAX_BUBBLES) {
                bubbles.removeFirst();
            }

            TradePrintDto print = new TradePrintDto(
                    tick.timestampMs(), tick.contractLabel(), tick.tradePrice(),
                    tick.tradeQty(), valueCr, side, isLarge, isWhale);
            tape.addFirst(print);
            if (tape.size() > MAX_TAPE) {
                tape.removeLast();
            }

            detectMicrostructure(tick, orderBook, valueCr, isLarge, alerts);
        }

        // Record Heatmap column from active DOM
        recordHeatmapColumn(tick.timestampMs(), orderBook);
        prevSpot = tick.spotPrice();

        return new TradeOutcome(side, valueCr, isWhale, alerts);
    }

    private void detectMicrostructure(
            MarketTickEvent tick,
            OrderBookTracker orderBook,
            double valueCr,
            boolean isLarge,
            List<AlertEvent> alerts) {
        long now = tick.timestampMs();
        if (now - lastMicroAlertMs < 4000) {
            return;
        }

        if (isLarge && valueCr >= 5.0) {
            lastMicroAlertMs = now;
            alerts.add(AlertEvent.create(
                    UUID.randomUUID().toString(), symbol, AlertType.LARGE_ORDER,
                    now, tick.spotPrice(), valueCr,
                    String.format("Large order detected: ₹%.2f Cr (%s)", valueCr, tick.contractLabel())));
            return;
        }

        double roundedSpot = Math.round(tick.spotPrice());
        Deque<Long> hits = fillTimestampsAtSpot.computeIfAbsent(roundedSpot, k -> new ArrayDeque<>());
        hits.addLast(now);
        while (!hits.isEmpty() && now - hits.peekFirst() > 10_000L) {
            hits.removeFirst();
        }
        if (hits.size() >= 5 && (!orderBook.getBids().isEmpty() || !orderBook.getAsks().isEmpty())) {
            hits.clear();
            lastMicroAlertMs = now;
            boolean atWall = (orderBook.getStrongestBidWall() != null
                    && Math.abs(orderBook.getStrongestBidWall() - tick.spotPrice()) < symbol.getReferenceSpot() * 0.002)
                    || (orderBook.getStrongestAskWall() != null
                    && Math.abs(orderBook.getStrongestAskWall() - tick.spotPrice()) < symbol.getReferenceSpot() * 0.002);

            AlertType type = atWall ? AlertType.ABSORPTION : AlertType.ICEBERG;
            alerts.add(AlertEvent.create(
                    UUID.randomUUID().toString(), symbol, type,
                    now, tick.spotPrice(), valueCr,
                    type == AlertType.ABSORPTION
                            ? "Institutional absorption at liquidity wall " + roundedSpot
                            : "Repeated refill / Iceberg activity near " + roundedSpot));
            return;
        }

        if (prevSpot > 0 && Math.abs(tick.spotPrice() - prevSpot) > symbol.getReferenceSpot() * 0.0025) {
            lastMicroAlertMs = now;
            alerts.add(AlertEvent.create(
                    UUID.randomUUID().toString(), symbol, AlertType.LIQUIDITY_SWEEP,
                    now, tick.spotPrice(), valueCr,
                    "Liquidity sweep / stop run detected near " + roundedSpot));
        }
    }

    private void recordHeatmapColumn(long timestampMs, OrderBookTracker orderBook) {
        List<DepthLevel> all = new ArrayList<>();
        all.addAll(orderBook.getBids());
        all.addAll(orderBook.getAsks());
        if (all.isEmpty()) {
            return;
        }
        long maxQty = all.stream().mapToLong(DepthLevel::qty).max().orElse(1L);
        List<HeatmapCellDto> cells = new ArrayList<>(all.size());
        for (DepthLevel lvl : all) {
            double intensity = Math.min(1.0, (double) lvl.qty() / Math.max(1L, maxQty));
            cells.add(new HeatmapCellDto(lvl.price(), intensity));
        }
        heatmap.addLast(new HeatmapColumnDto(timestampMs, cells));
        if (heatmap.size() > MAX_HEATMAP_COLS) {
            heatmap.removeFirst();
        }
    }

    public VolumeProfileDto buildVolumeProfile() {
        if (volumeByPrice.isEmpty()) {
            return new VolumeProfileDto(0.0, 0.0, 0.0, List.of());
        }
        List<VolumeProfileBucketDto> buckets = new ArrayList<>(volumeByPrice.size());
        double pocPrice = 0.0;
        long maxVol = -1L;
        long totalVol = 0L;

        for (Map.Entry<Double, long[]> entry : volumeByPrice.entrySet()) {
            long b = entry.getValue()[0];
            long s = entry.getValue()[1];
            long t = b + s;
            totalVol += t;
            if (t > maxVol) {
                maxVol = t;
                pocPrice = entry.getKey();
            }
            buckets.add(new VolumeProfileBucketDto(entry.getKey(), b, s, t));
        }

        // Compute 70% Value Area around POC
        List<VolumeProfileBucketDto> sortedByVol = new ArrayList<>(buckets);
        sortedByVol.sort(Comparator.comparingLong(VolumeProfileBucketDto::totalVol).reversed());
        long target70 = (long) (totalVol * 0.70);
        long acc = 0L;
        double vah = pocPrice;
        double val = pocPrice;
        for (VolumeProfileBucketDto b : sortedByVol) {
            acc += b.totalVol();
            vah = Math.max(vah, b.price());
            val = Math.min(val, b.price());
            if (acc >= target70) {
                break;
            }
        }

        return new VolumeProfileDto(pocPrice, vah, val, buckets);
    }

    public long getCvd() {
        return cvd;
    }

    public List<VolumeBubbleDto> getRecentBubbles() {
        return List.copyOf(bubbles);
    }

    public List<HeatmapColumnDto> getRecentHeatmap() {
        return List.copyOf(heatmap);
    }

    public List<TradePrintDto> getRecentTape() {
        return List.copyOf(tape);
    }
}
