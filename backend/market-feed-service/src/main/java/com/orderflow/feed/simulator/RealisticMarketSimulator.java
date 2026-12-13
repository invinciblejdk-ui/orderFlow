package com.orderflow.feed.simulator;

import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.model.DepthLevel;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import com.orderflow.feed.publisher.TickPublisher;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;

/**
 * Generates realistic simultaneous order-flow, 20/5-level DOM snapshots,
 * CE/PE option prints, ₹10 Cr+ whale orders, and ₹50 Cr+ 3-second velocity bursts
 * across all 7 supported instruments for 24/7 development & live demonstration.
 */
@Component
public class RealisticMarketSimulator {

    private static final class SimState {
        double spot;
        double cePrice;
        double pePrice;
        int tickCount;
        int wallLevelBid = 3;
        int wallLevelAsk = 4;

        SimState(double spot) {
            this.spot = spot;
            this.cePrice = Math.max(85.0, spot * 0.0085);
            this.pePrice = Math.max(80.0, spot * 0.0082);
        }
    }

    private final TickPublisher publisher;
    private final Random random = new Random();
    private final Map<InstrumentKey, SimState> states = new EnumMap<>(InstrumentKey.class);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean running = new AtomicBoolean(false);

    public RealisticMarketSimulator(TickPublisher publisher) {
        this.publisher = publisher;
        for (InstrumentKey key : InstrumentKey.values()) {
            states.put(key, new SimState(key.getReferenceSpot()));
        }
    }

    public void start() {
        if (running.compareAndSet(false, true)) {
            scheduler.scheduleAtFixedRate(this::emitRoundForAll7Instruments, 250, 200, TimeUnit.MILLISECONDS);
        }
    }

    public void stop() {
        running.set(false);
    }

    public boolean isRunning() {
        return running.get();
    }

    private void emitRoundForAll7Instruments() {
        if (!running.get()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (InstrumentKey key : InstrumentKey.values()) {
            emitForInstrument(key, now);
        }
    }

    private void emitForInstrument(InstrumentKey key, long now) {
        SimState st = states.get(key);
        st.tickCount++;

        double step = key.getTickSize() * (key == InstrumentKey.NATURALGAS ? 2 : 10);
        // Periodic directional wave + lead-lag burst every ~35 ticks
        boolean velocityBurst = (st.tickCount % 45 >= 35 && st.tickCount % 45 <= 39);
        boolean bullishBias = (st.tickCount / 45) % 2 == 0;

        double drift = velocityBurst
                ? (bullishBias ? step * 1.4 : -step * 1.4)
                : (random.nextDouble() - 0.49) * step;

        st.spot = roundToTick(st.spot + drift, key.getTickSize());
        st.cePrice = Math.max(12.0, roundToTick(st.cePrice + drift * 0.45, 0.05));
        st.pePrice = Math.max(12.0, roundToTick(st.pePrice - drift * 0.45, 0.05));

        OptionType optType = (st.tickCount % 2 == 0) ? OptionType.CE : OptionType.PE;
        double optPrice = optType == OptionType.CE ? st.cePrice : st.pePrice;
        String contract = key.name() + " ATM " + optType.name();

        // Build 20-level (NSE) or 5-level (BSE/MCX) Depth Book around Spot
        int depthCount = key.getGuaranteedDepthLevels();
        double tick = key.getTickSize() * (key == InstrumentKey.NATURALGAS ? 1 : 5);
        List<DepthLevel> bids = new ArrayList<>(depthCount);
        List<DepthLevel> asks = new ArrayList<>(depthCount);

        double bestBid = roundToTick(st.spot - tick, key.getTickSize());
        double bestAsk = roundToTick(st.spot + tick, key.getTickSize());

        for (int i = 0; i < depthCount; i++) {
            long baseBidQty = (15 + random.nextInt(40)) * (long) key.getDefaultLotSize();
            long baseAskQty = (15 + random.nextInt(40)) * (long) key.getDefaultLotSize();
            boolean bidWall = (i == st.wallLevelBid);
            boolean askWall = (i == st.wallLevelAsk);
            if (bidWall) {
                baseBidQty *= 6;
            }
            if (askWall) {
                baseAskQty *= 6;
            }
            bids.add(new DepthLevel(roundToTick(bestBid - i * tick, key.getTickSize()),
                    baseBidQty, 4 + random.nextInt(25), bidWall));
            asks.add(new DepthLevel(roundToTick(bestAsk + i * tick, key.getTickSize()),
                    baseAskQty, 4 + random.nextInt(25), askWall));
        }

        // Trade price triggers Quote-Rule classification: >= bestAsk (BUY) or <= bestBid (SELL)
        boolean aggressiveBuy = velocityBurst
                ? (bullishBias ? (optType == OptionType.CE) : (optType == OptionType.PE))
                : random.nextBoolean();
        double tradePrice = optPrice;
        double syntheticOptionBid = roundToTick(optPrice - 0.10, 0.05);
        double syntheticOptionAsk = roundToTick(optPrice + 0.10, 0.05);
        double execPrice = aggressiveBuy ? syntheticOptionAsk : syntheticOptionBid;

        // Normal trades vs ₹10 Cr+ Whale / ₹50 Cr+ 3s Velocity Burst trades
        long qty;
        if (velocityBurst) {
            // Target ~₹12-18 Cr per tick across 4-5 ticks => crosses ₹50 Cr in 3s
            double targetRupees = (11.0 + random.nextDouble() * 6.0) * 10_000_000.0;
            qty = Math.max(key.getDefaultLotSize(), (long) (targetRupees / Math.max(1.0, execPrice)));
        } else if (st.tickCount % 18 == 0) {
            // Single Whale print >= ₹10 Cr
            double targetRupees = (10.5 + random.nextDouble() * 4.5) * 10_000_000.0;
            qty = Math.max(key.getDefaultLotSize(), (long) (targetRupees / Math.max(1.0, execPrice)));
        } else {
            qty = (long) key.getDefaultLotSize() * (5 + random.nextInt(35));
        }

        publisher.publish(new MarketTickEvent(
                key,
                now,
                optType,
                contract,
                st.spot,
                execPrice,
                qty,
                syntheticOptionBid,
                syntheticOptionAsk,
                1_250_000L + st.tickCount * 100L,
                bids,
                asks));
    }

    private static double roundToTick(double value, double tickSize) {
        if (tickSize <= 0) {
            return value;
        }
        return Math.round(value / tickSize) * tickSize;
    }
}
