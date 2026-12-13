package com.orderflow.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.events.AlertType;
import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.model.AggressorSide;
import com.orderflow.contracts.model.DepthLevel;
import com.orderflow.contracts.model.EngineConfigDto;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import com.orderflow.engine.bookmap.OrderBookTracker;
import com.orderflow.engine.context.InstrumentContextManager;
import com.orderflow.engine.institutional.InstitutionalAnalyticsEngine;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClient;
import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryProperties;

class InstitutionalEnginesTest {

    @Test
    void detectsWhaleFlowAndThreeSecondVelocityBlast() {
        InstitutionalAnalyticsEngine engine = new InstitutionalAnalyticsEngine(InstrumentKey.NIFTY);
        OrderBookTracker book = new OrderBookTracker();
        book.update(
                List.of(new DepthLevel(24340.0, 50000, 20, true)),
                List.of(new DepthLevel(24370.0, 45000, 18, true)),
                3.0, 24350.0, 0);

        EngineConfigDto cfg = EngineConfigDto.defaults(); // ₹10 Cr whale, ₹50 Cr 3s velocity
        long t0 = 1_000_000L;

        // 4 aggressive CE BUY whale prints of ₹15 Cr each within 1.5 seconds -> ₹60 Cr in 3s
        List<AlertEvent> collected = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            MarketTickEvent tick = new MarketTickEvent(
                    InstrumentKey.NIFTY, t0 + i * 400L, OptionType.CE, "NIFTY ATM CE",
                    24350.0 + i * 2, 150.0, 1_000_000L, 149.9, 150.0, 100000L,
                    book.getBids(), book.getAsks());
            var result = engine.onTick(tick, AggressorSide.BUY, 15.0, true, book, cfg);
            collected.addAll(result.alerts());
        }

        assertTrue(collected.stream().anyMatch(a -> a.alertType() == AlertType.VELOCITY_BLAST_CALL),
                "Expected CALL BUY Velocity Blast once 3s whale flow exceeds ₹50 Cr");

        // Advance past 3000ms window without new whale flow -> 3s velocity drops back to 0
        MarketTickEvent later = new MarketTickEvent(
                InstrumentKey.NIFTY, t0 + 5000L, OptionType.CE, "NIFTY ATM CE",
                24360.0, 152.0, 750L, 151.9, 152.0, 100000L,
                book.getBids(), book.getAsks());
        var afterWindow = engine.onTick(later, AggressorSide.BUY, 0.01, false, book, cfg);
        assertEquals(0.0, afterWindow.flow().velocity3sCr(), 0.001);
    }

    @Test
    void infersL2DepthAddModifyCancel() {
        OrderBookTracker tracker = new OrderBookTracker();
        tracker.update(
                List.of(new DepthLevel(100.0, 1000, 5, false)),
                List.of(new DepthLevel(101.0, 1000, 5, false)),
                3.0, 100.0, 0);

        // Bid at 100 increases by 400 (modify), Ask at 101 decreases by 300 with 100 traded -> 200 cancelled
        tracker.update(
                List.of(new DepthLevel(100.0, 1400, 6, false), new DepthLevel(99.5, 500, 2, false)),
                List.of(new DepthLevel(101.0, 700, 4, false)),
                3.0, 101.0, 100);

        assertEquals(500, tracker.getLastDiff().addedQty());
        assertEquals(400, tracker.getLastDiff().modifiedQty());
        assertEquals(200, tracker.getLastDiff().cancelledQty());
    }

    @Test
    void isolatesAllSevenInstrumentsSimultaneously() throws InterruptedException {
        InstrumentContextManager manager = new InstrumentContextManager(
                new SimpleDiscoveryClient(new SimpleDiscoveryProperties()));
        try {
            long now = System.currentTimeMillis();
            manager.onIncomingTick(new MarketTickEvent(
                    InstrumentKey.NIFTY, now, OptionType.CE, "NIFTY CE",
                    24400.0, 200.0, 750_000L, 199.5, 200.0, 1000L,
                    List.of(new DepthLevel(24395.0, 5000, 10, true)),
                    List.of(new DepthLevel(24405.0, 4000, 8, false))));
            manager.onIncomingTick(new MarketTickEvent(
                    InstrumentKey.CRUDEOIL, now, OptionType.PE, "CRUDEOIL PE",
                    6080.0, 100.0, 100L, 99.5, 100.0, 500L,
                    List.of(new DepthLevel(6079.0, 300, 2, false)),
                    List.of(new DepthLevel(6081.0, 200, 2, false))));

            Thread.sleep(150);

            var niftySnap = manager.getSnapshot(InstrumentKey.NIFTY);
            var crudeSnap = manager.getSnapshot(InstrumentKey.CRUDEOIL);
            var bankNiftySnap = manager.getSnapshot(InstrumentKey.BANKNIFTY);

            assertTrue(niftySnap.latestFrame().flow().totalNetCr() > 10.0);
            assertTrue(crudeSnap.latestFrame().flow().totalNetCr() < 0.0);
            assertEquals(null, bankNiftySnap.latestFrame());
            assertEquals(7, manager.getAllSummaries().size());
        } finally {
            manager.shutdown();
        }
    }
}
