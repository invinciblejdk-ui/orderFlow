package com.orderflow.feed.dhan;

import com.orderflow.contracts.events.MarketTickEvent;
import com.orderflow.contracts.model.DepthLevel;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Decodes DhanHQ v2 little-endian binary WebSocket packets from both:
 * 1) Standard Market Feed (Ticker=2, Quote=4, Full=8 with 5-level depth)
 * 2) 20-Level Market Depth Feed (Bid=41, Ask=51)
 */
@Component
public class DhanBinaryDecoder {

    public static final int CODE_TICKER = 2;
    public static final int CODE_QUOTE = 4;
    public static final int CODE_FULL = 8;
    public static final int CODE_TWENTY_BID = 41;
    public static final int CODE_TWENTY_ASK = 51;
    public static final int CODE_DISCONNECT = 50;

    public record TwentyDepthPacket(
            InstrumentKey symbol,
            String label,
            boolean isBidSide,
            List<DepthLevel> levels
    ) {}

    public Optional<MarketTickEvent> decodeStandardPacket(
            ByteBuffer raw,
            SecurityMappingRegistry registry) {
        if (raw.remaining() < 8) {
            return Optional.empty();
        }
        raw.order(ByteOrder.LITTLE_ENDIAN);
        int responseCode = raw.get() & 0xFF;
        raw.get(); // message length / reserved
        short segmentCode = raw.getShort();
        int securityId = raw.getInt();

        SecurityMappingRegistry.MappedSecurity sec =
                registry.lookup(segmentCode, String.valueOf(securityId)).orElse(null);
        if (sec == null) {
            return Optional.empty();
        }

        long now = System.currentTimeMillis();
        if (responseCode == CODE_TICKER && raw.remaining() >= 4) {
            double ltp = raw.getFloat();
            return Optional.of(new MarketTickEvent(
                    sec.symbol(), now, sec.optionType(), sec.label(),
                    sec.optionType() == OptionType.SPOT ? ltp : 0.0,
                    ltp, 0L, ltp, ltp, 0L, List.of(), List.of()));
        }

        if ((responseCode == CODE_QUOTE || responseCode == CODE_FULL) && raw.remaining() >= 42) {
            double ltp = raw.getFloat();
            short ltq = raw.getShort();
            raw.getInt(); // ltt
            raw.getFloat(); // atp
            raw.getInt(); // total volume
            raw.getInt(); // total sell qty
            raw.getInt(); // total buy qty
            raw.getInt(); // open
            raw.getInt(); // close
            raw.getInt(); // high
            raw.getInt(); // low

            long oi = 0L;
            List<DepthLevel> bids = new ArrayList<>();
            List<DepthLevel> asks = new ArrayList<>();

            if (responseCode == CODE_FULL && raw.remaining() >= 100) {
                oi = raw.getInt();
                for (int i = 0; i < 5 && raw.remaining() >= 20; i++) {
                    int bidQty = raw.getInt();
                    int askQty = raw.getInt();
                    short bidOrders = raw.getShort();
                    short askOrders = raw.getShort();
                    double bidPrice = raw.getFloat();
                    double askPrice = raw.getFloat();
                    if (bidPrice > 0) {
                        bids.add(new DepthLevel(bidPrice, bidQty, bidOrders, false));
                    }
                    if (askPrice > 0) {
                        asks.add(new DepthLevel(askPrice, askQty, askOrders, false));
                    }
                }
            }

            double bestBid = bids.isEmpty() ? ltp : bids.get(0).price();
            double bestAsk = asks.isEmpty() ? ltp : asks.get(0).price();
            return Optional.of(new MarketTickEvent(
                    sec.symbol(), now, sec.optionType(), sec.label(),
                    sec.optionType() == OptionType.SPOT ? ltp : 0.0,
                    ltp, Math.max(0L, ltq), bestBid, bestAsk, oi, bids, asks));
        }

        return Optional.empty();
    }

    /**
     * Decodes DhanHQ 20-Level Market Depth binary packet (12-byte header + 20 x 16-byte levels).
     */
    public Optional<TwentyDepthPacket> decodeTwentyDepthPacket(
            ByteBuffer raw,
            SecurityMappingRegistry registry) {
        if (raw.remaining() < 12) {
            return Optional.empty();
        }
        raw.order(ByteOrder.LITTLE_ENDIAN);
        raw.getShort(); // message length
        int responseCode = raw.get() & 0xFF;
        int segmentCode = raw.get() & 0xFF;
        int securityId = raw.getInt();
        raw.getInt(); // message sequence

        if (responseCode != CODE_TWENTY_BID && responseCode != CODE_TWENTY_ASK) {
            return Optional.empty();
        }

        SecurityMappingRegistry.MappedSecurity sec =
                registry.lookup(segmentCode, String.valueOf(securityId)).orElse(null);
        if (sec == null) {
            return Optional.empty();
        }

        List<DepthLevel> levels = decodeTwentyDepthSide(raw);
        return Optional.of(new TwentyDepthPacket(
                sec.symbol(), sec.label(), responseCode == CODE_TWENTY_BID, levels));
    }

    public List<DepthLevel> decodeTwentyDepthSide(ByteBuffer raw) {
        List<DepthLevel> levels = new ArrayList<>(20);
        raw.order(ByteOrder.LITTLE_ENDIAN);
        while (raw.remaining() >= 16 && levels.size() < 20) {
            double price = raw.getDouble();
            int qty = raw.getInt();
            int orders = raw.getInt();
            if (price > 0 && qty > 0) {
                levels.add(new DepthLevel(price, qty, orders, false));
            }
        }
        return levels;
    }

    public static InstrumentKey parseInstrument(String symbol) {
        return InstrumentKey.valueOf(symbol.toUpperCase());
    }
}
