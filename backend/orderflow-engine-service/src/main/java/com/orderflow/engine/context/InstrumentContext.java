package com.orderflow.engine.context;

import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.events.InstrumentSummaryDto;
import com.orderflow.contracts.events.MarketFrame;
import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.events.SymbolSnapshotResponse;
import com.orderflow.contracts.model.EngineConfigDto;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.engine.bookmap.BookmapAnalyticsEngine;
import com.orderflow.engine.bookmap.OrderBookTracker;
import com.orderflow.engine.institutional.InstitutionalAnalyticsEngine;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Fully isolated single-writer execution context for one of the 7 instruments.
 * Ensures zero mixing of depth books, historical buffers, or institutional states across symbols.
 */
public class InstrumentContext {

    private static final int MAX_RECENT_ALERTS = 40;

    private final InstrumentKey symbol;
    private final OrderBookTracker orderBook = new OrderBookTracker();
    private final BookmapAnalyticsEngine bookmap;
    private final InstitutionalAnalyticsEngine institutional;
    private final ExecutorService singleWriter;
    private final Deque<AlertEvent> recentAlerts = new ArrayDeque<>();

    private volatile MarketFrame latestFrame;

    public InstrumentContext(InstrumentKey symbol) {
        this.symbol = symbol;
        this.bookmap = new BookmapAnalyticsEngine(symbol);
        this.institutional = new InstitutionalAnalyticsEngine(symbol);
        this.singleWriter = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ctx-" + symbol.name().toLowerCase());
            t.setDaemon(true);
            return t;
        });
    }

    public void submitTick(
            MarketTickEvent tick,
            EngineConfigDto config,
            Consumer<MarketFrame> frameConsumer,
            Consumer<AlertEvent> alertConsumer) {
        singleWriter.execute(() -> processTick(tick, config, frameConsumer, alertConsumer));
    }

    private void processTick(
            MarketTickEvent tick,
            EngineConfigDto config,
            Consumer<MarketFrame> frameConsumer,
            Consumer<AlertEvent> alertConsumer) {

        orderBook.update(
                tick.bids(),
                tick.asks(),
                config.liquidityWallMultiplier(),
                tick.tradePrice(),
                tick.tradeQty());

        BookmapAnalyticsEngine.TradeOutcome bookmapOut =
                bookmap.onTick(tick, orderBook, config.whaleThresholdCr());

        InstitutionalAnalyticsEngine.InstitutionalStepResult instOut =
                institutional.onTick(
                        tick,
                        bookmapOut.side(),
                        bookmapOut.valueCr(),
                        bookmapOut.isWhale(),
                        orderBook,
                        config);

        MarketFrame frame = new MarketFrame(
                "MARKET_FRAME",
                symbol,
                tick.timestampMs(),
                tick.spotPrice(),
                instOut.leadLagDeltaSec(),
                instOut.leadLagBreakout(),
                instOut.flow(),
                instOut.levels(),
                bookmap.getCvd(),
                new MarketFrame.DomSnapshot(orderBook.getBids(), orderBook.getAsks()),
                orderBook.getLastDiff(),
                bookmap.buildVolumeProfile(),
                bookmap.getRecentBubbles(),
                bookmap.getRecentHeatmap(),
                bookmap.getRecentTape());

        this.latestFrame = frame;
        frameConsumer.accept(frame);

        List<AlertEvent> allAlerts = new ArrayList<>();
        allAlerts.addAll(bookmapOut.alerts());
        allAlerts.addAll(instOut.alerts());

        for (AlertEvent alert : allAlerts) {
            synchronized (recentAlerts) {
                recentAlerts.addFirst(alert);
                if (recentAlerts.size() > MAX_RECENT_ALERTS) {
                    recentAlerts.removeLast();
                }
            }
            alertConsumer.accept(alert);
        }
    }

    public SymbolSnapshotResponse snapshot() {
        List<AlertEvent> alertsCopy;
        synchronized (recentAlerts) {
            alertsCopy = List.copyOf(recentAlerts);
        }
        return new SymbolSnapshotResponse(symbol, latestFrame, institutional.getFlowHistory(), alertsCopy);
    }

    public InstrumentSummaryDto summary() {
        MarketFrame f = latestFrame;
        return new InstrumentSummaryDto(
                symbol,
                symbol.getDisplayName(),
                symbol.getDefaultSegment(),
                symbol.getGuaranteedDepthLevels(),
                f != null ? f.spotPrice() : symbol.getReferenceSpot(),
                f != null ? f.flow().totalNetCr() : 0.0,
                f != null ? f.flow().whaleFlowCr() : 0.0,
                f != null ? f.flow().velocity3sCr() : 0.0,
                f != null ? f.cvd() : 0L,
                f != null ? f.timestampMs() : System.currentTimeMillis());
    }

    public void shutdown() {
        singleWriter.shutdownNow();
    }
}
