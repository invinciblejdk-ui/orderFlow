package com.orderflow.engine.institutional;

import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.events.AlertType;
import com.orderflow.contracts.events.MarketFrame.AutoTradeLevels;
import com.orderflow.contracts.events.MarketFrame.FlowSnapshot;
import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.events.SymbolSnapshotResponse.FlowHistoryPoint;
import com.orderflow.contracts.model.AggressorSide;
import com.orderflow.contracts.model.EngineConfigDto;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import com.orderflow.engine.bookmap.OrderBookTracker;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Implements all 6 Custom Institutional Engines per isolated InstrumentContext:
 * 1) Dual-Line Institutional Premium Flow (White Total Net + Gold >= ₹10 Cr Whale, 0 baseline)
 * 2) Live Spot Index Visualizer (1–2s Lead-Lag Breakout/Reversal)
 * 3) Context-Isolated Flow History Ring Buffer
 * 4) Automated Entry, Stop-Loss & Target Engine anchored to DOM Liquidity Walls
 * 5) Institutional Directional Signal Engine (Zero-Cross + Sequential Expansion + Spot Confirmation)
 * 6) Institutional Velocity & Reversal Engine (Strict 3s rolling >= ₹50 Cr Blast + Anti-Whipsaw)
 */
public class InstitutionalAnalyticsEngine {

    private static final int MAX_FLOW_HISTORY = 300;

    private record VelocitySample(long timestampMs, double signedWhaleDeltaCr) {}
    private record SpotSample(long timestampMs, double spotPrice, double whaleFlowCr) {}

    private final InstrumentKey symbol;

    // Engine 1: Dual-Line Premium Flow state (Crores)
    private double totalNetCr = 0.0;
    private double whaleFlowCr = 0.0;
    private double callNetCr = 0.0;
    private double putNetCr = 0.0;

    // Engine 2: Lead-Lag sliding window & Spot S&R rolling high/low
    private final Deque<SpotSample> spotWindow = new ArrayDeque<>();
    private final Deque<Double> recentSpots = new ArrayDeque<>();
    private double leadLagDeltaSec = 0.0;
    private boolean leadLagBreakout = false;
    private double sessionHighSpot = Double.NEGATIVE_INFINITY;
    private double sessionLowSpot = Double.POSITIVE_INFINITY;

    // Engine 3: Context-Switcher history
    private final Deque<FlowHistoryPoint> flowHistory = new ArrayDeque<>();

    // Engine 5: Directional Signal state
    private double prevTotalNetCr = 0.0;
    private double prevDeltaCr = 0.0;
    private int positiveStreak = 0;
    private int negativeStreak = 0;

    // Engine 6: Strict 3-second rolling Velocity & Anti-Whipsaw
    private final Deque<VelocitySample> velocityWindow = new ArrayDeque<>();
    private double velocity3sCr = 0.0;
    private long lastSignalTimestampMs = 0L;
    private String activeBias = "NEUTRAL";

    public InstitutionalAnalyticsEngine(InstrumentKey symbol) {
        this.symbol = symbol;
    }

    public record InstitutionalStepResult(
            FlowSnapshot flow,
            AutoTradeLevels levels,
            double leadLagDeltaSec,
            boolean leadLagBreakout,
            List<AlertEvent> alerts
    ) {}

    public InstitutionalStepResult onTick(
            MarketTickEvent tick,
            AggressorSide side,
            double valueCr,
            boolean isWhale,
            OrderBookTracker orderBook,
            EngineConfigDto config) {

        long now = tick.timestampMs();
        List<AlertEvent> alerts = new ArrayList<>();

        // Update session Spot extremes & rolling 20-tick micro S&R levels
        double recentResistance = Double.NEGATIVE_INFINITY;
        double recentSupport = Double.POSITIVE_INFINITY;
        for (Double sp : recentSpots) {
            recentResistance = Math.max(recentResistance, sp);
            recentSupport = Math.min(recentSupport, sp);
        }
        if (tick.spotPrice() > 0) {
            sessionHighSpot = Math.max(sessionHighSpot, tick.spotPrice());
            sessionLowSpot = Math.min(sessionLowSpot, tick.spotPrice());
            recentSpots.addLast(tick.spotPrice());
            if (recentSpots.size() > 20) {
                recentSpots.removeFirst();
            }
        }
        boolean spotBreakoutUp = recentSpots.size() >= 5 && tick.spotPrice() >= recentResistance;
        boolean spotBreakoutDown = recentSpots.size() >= 5 && tick.spotPrice() <= recentSupport;

        // --- Engine 1: Dual-Line Institutional Premium Flow (Separate CE & PE) ---
        double signedDeltaCr = computeDirectionalContribution(tick.instrumentType(), side, valueCr);
        if (tick.instrumentType() == OptionType.CE) {
            callNetCr += (side == AggressorSide.BUY ? valueCr : -valueCr);
        } else if (tick.instrumentType() == OptionType.PE) {
            putNetCr += (side == AggressorSide.BUY ? valueCr : -valueCr);
        }

        prevTotalNetCr = totalNetCr;
        totalNetCr += signedDeltaCr;

        double whaleDeltaCr = isWhale ? signedDeltaCr : 0.0;
        whaleFlowCr += whaleDeltaCr;

        // --- Engine 6: Strict 3-Second Rolling Velocity Window ---
        if (whaleDeltaCr != 0.0) {
            velocityWindow.addLast(new VelocitySample(now, whaleDeltaCr));
        }
        long cutoff3s = now - config.velocityWindowMs();
        while (!velocityWindow.isEmpty() && velocityWindow.peekFirst().timestampMs() < cutoff3s) {
            velocityWindow.removeFirst();
        }
        velocity3sCr = velocityWindow.stream().mapToDouble(VelocitySample::signedWhaleDeltaCr).sum();

        // --- Engine 2: Live Spot Lead-Lag Detection (1–2s Window) ---
        spotWindow.addLast(new SpotSample(now, tick.spotPrice(), whaleFlowCr));
        long cutoffLeadLag = now - config.leadLagWindowMs();
        while (spotWindow.size() > 2 && spotWindow.peekFirst().timestampMs() < cutoffLeadLag) {
            spotWindow.removeFirst();
        }
        SpotSample oldest = spotWindow.peekFirst();
        leadLagBreakout = false;
        if (oldest != null && oldest.spotPrice() > 0) {
            double whaleJump = Math.abs(whaleFlowCr - oldest.whaleFlowCr());
            double spotPctMove = Math.abs(tick.spotPrice() - oldest.spotPrice()) / oldest.spotPrice();
            if (whaleJump >= config.whaleThresholdCr() && spotPctMove < 0.0012) {
                leadLagDeltaSec = (now - oldest.timestampMs()) / 1000.0;
                leadLagBreakout = true;
            } else {
                leadLagDeltaSec = 0.0;
            }
        }

        // --- Engine 5: Directional Expansion Streaks & Zero-Cross ---
        if (signedDeltaCr > 0) {
            positiveStreak = (prevDeltaCr >= 0) ? positiveStreak + 1 : 1;
            negativeStreak = 0;
        } else if (signedDeltaCr < 0) {
            negativeStreak = (prevDeltaCr <= 0) ? negativeStreak + 1 : 1;
            positiveStreak = 0;
        }
        prevDeltaCr = signedDeltaCr;

        boolean cooldownPassed = (now - lastSignalTimestampMs) >= config.antiWhipsawCooldownMs();

        // Check Velocity Blast (>= ₹50 Cr in 3s)
        if (cooldownPassed && Math.abs(velocity3sCr) >= config.velocityThresholdCr()) {
            boolean bullBlast = velocity3sCr > 0;
            activeBias = bullBlast ? "BULL" : "BEAR";
            lastSignalTimestampMs = now;
            AlertType type = bullBlast ? AlertType.VELOCITY_BLAST_CALL : AlertType.VELOCITY_BLAST_PUT;
            alerts.add(AlertEvent.create(
                    UUID.randomUUID().toString(),
                    symbol,
                    type,
                    now,
                    tick.spotPrice(),
                    velocity3sCr,
                    String.format("%s Velocity Blast: ₹%.2f Cr in 3s",
                            bullBlast ? "CALL BUY" : "PUT BUY", Math.abs(velocity3sCr))));
        } else if (cooldownPassed) {
            // Check Engine 5: Zero-Cross + Sequential Expansion + Spot Confirmation
            boolean crossedAboveZero = prevTotalNetCr <= 0.0 && totalNetCr > 0.0;
            boolean crossedBelowZero = prevTotalNetCr >= 0.0 && totalNetCr < 0.0;
            int reqStreak = config.sequentialExpansionTicks();

            if ((crossedAboveZero || totalNetCr > 0)
                    && positiveStreak >= reqStreak
                    && whaleFlowCr > 0
                    && spotBreakoutUp) {
                activeBias = "BULL";
                lastSignalTimestampMs = now;
                alerts.add(AlertEvent.create(
                        UUID.randomUUID().toString(), symbol, AlertType.CALL_BUY, now, tick.spotPrice(), totalNetCr,
                        String.format("CALL BUY confirmed (Spot Breakout + Expansion): Net ₹%.2f Cr | Whale ₹%.2f Cr",
                                totalNetCr, whaleFlowCr)));
            } else if ((crossedBelowZero || totalNetCr < 0)
                    && negativeStreak >= reqStreak
                    && whaleFlowCr < 0
                    && spotBreakoutDown) {
                activeBias = "BEAR";
                lastSignalTimestampMs = now;
                alerts.add(AlertEvent.create(
                        UUID.randomUUID().toString(), symbol, AlertType.PUT_BUY, now, tick.spotPrice(), totalNetCr,
                        String.format("PUT BUY confirmed (Spot Breakdown + Expansion): Net ₹%.2f Cr | Whale ₹%.2f Cr",
                                totalNetCr, whaleFlowCr)));
            } else if (detectRangeReversal(tick.spotPrice(), signedDeltaCr)) {
                lastSignalTimestampMs = now;
                alerts.add(AlertEvent.create(
                        UUID.randomUUID().toString(), symbol, AlertType.REVERSAL, now, tick.spotPrice(), whaleFlowCr,
                        String.format("Range-bound Reversal detected near %.2f", tick.spotPrice())));
            }
        }

        if (leadLagBreakout && alerts.isEmpty() && (now - lastSignalTimestampMs) >= 3000) {
            alerts.add(AlertEvent.create(
                    UUID.randomUUID().toString(), symbol, AlertType.LEAD_LAG_BREAKOUT, now, tick.spotPrice(), whaleFlowCr,
                    String.format("Lead-Lag divergence (%.2fs ahead of Spot)", leadLagDeltaSec)));
        }

        // --- Engine 4: Automated Entry, Stop-Loss & Target anchored to Liquidity Walls ---
        AutoTradeLevels levels = computeAutoTradeLevels(tick.spotPrice(), orderBook);

        // --- Engine 3: Context-Switcher Historical Buffer ---
        flowHistory.addLast(new FlowHistoryPoint(now, totalNetCr, whaleFlowCr, tick.spotPrice()));
        if (flowHistory.size() > MAX_FLOW_HISTORY) {
            flowHistory.removeFirst();
        }

        FlowSnapshot flow = new FlowSnapshot(totalNetCr, whaleFlowCr, callNetCr, putNetCr, velocity3sCr);
        return new InstitutionalStepResult(flow, levels, leadLagDeltaSec, leadLagBreakout, alerts);
    }

    private double computeDirectionalContribution(OptionType optType, AggressorSide side, double valueCr) {
        if (optType == OptionType.CE) {
            return side == AggressorSide.BUY ? valueCr : -valueCr;
        }
        if (optType == OptionType.PE) {
            return side == AggressorSide.BUY ? -valueCr : valueCr;
        }
        return side == AggressorSide.BUY ? valueCr : -valueCr;
    }

    private boolean detectRangeReversal(double spotPrice, double signedDeltaCr) {
        if (!Double.isFinite(sessionHighSpot) || !Double.isFinite(sessionLowSpot)) {
            return false;
        }
        double range = sessionHighSpot - sessionLowSpot;
        if (range <= symbol.getTickSize() * 5) {
            return false;
        }
        boolean nearTop = (sessionHighSpot - spotPrice) <= range * 0.15;
        boolean nearBottom = (spotPrice - sessionLowSpot) <= range * 0.15;
        return (nearTop && signedDeltaCr < -5.0 && "BULL".equals(activeBias))
                || (nearBottom && signedDeltaCr > 5.0 && "BEAR".equals(activeBias));
    }

    private AutoTradeLevels computeAutoTradeLevels(double spot, OrderBookTracker orderBook) {
        Double bidWall = orderBook.getStrongestBidWall();
        Double askWall = orderBook.getStrongestAskWall();
        double buffer = Math.max(symbol.getTickSize() * 4, spot * 0.0005);

        if ("BULL".equals(activeBias)) {
            double entry = round(spot);
            double sl = round((bidWall != null ? bidWall : spot - buffer * 3) - buffer);
            double risk = Math.max(buffer, entry - sl);
            double target = round(askWall != null && askWall > entry + risk ? askWall : entry + risk * 1.8);
            return new AutoTradeLevels(entry, sl, target, bidWall, askWall);
        }
        if ("BEAR".equals(activeBias)) {
            double entry = round(spot);
            double sl = round((askWall != null ? askWall : spot + buffer * 3) + buffer);
            double risk = Math.max(buffer, sl - entry);
            double target = round(bidWall != null && bidWall < entry - risk ? bidWall : entry - risk * 1.8);
            return new AutoTradeLevels(entry, sl, target, bidWall, askWall);
        }
        return new AutoTradeLevels(null, null, null, bidWall, askWall);
    }

    private double round(double v) {
        double tick = symbol.getTickSize();
        return tick > 0 ? Math.round(v / tick) * tick : v;
    }

    public List<FlowHistoryPoint> getFlowHistory() {
        return List.copyOf(flowHistory);
    }
}
