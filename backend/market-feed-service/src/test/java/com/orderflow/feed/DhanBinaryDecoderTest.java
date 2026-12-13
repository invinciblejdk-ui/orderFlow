package com.orderflow.feed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import com.orderflow.feed.dhan.DhanBinaryDecoder;
import com.orderflow.feed.dhan.SecurityMappingRegistry;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.junit.jupiter.api.Test;

class DhanBinaryDecoderTest {

    @Test
    void decodesStandardSpotTickerAndTwentyDepthPacket() {
        DhanBinaryDecoder decoder = new DhanBinaryDecoder();
        SecurityMappingRegistry registry = new SecurityMappingRegistry();
        registry.register(InstrumentKey.NIFTY, OptionType.FUT, "NIFTY FUT", 2, "54321");

        // Standard Ticker (code=2, segment=0 IDX_I, securityId=13, ltp=24380.5)
        ByteBuffer tickerBuf = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
        tickerBuf.put((byte) DhanBinaryDecoder.CODE_TICKER);
        tickerBuf.put((byte) 16);
        tickerBuf.putShort((short) 0);
        tickerBuf.putInt(13);
        tickerBuf.putFloat(24380.5f);
        tickerBuf.flip();

        var tickOpt = decoder.decodeStandardPacket(tickerBuf, registry);
        assertTrue(tickOpt.isPresent());
        assertEquals(InstrumentKey.NIFTY, tickOpt.get().symbol());
        assertEquals(24380.5, tickOpt.get().spotPrice(), 0.01);

        // 20-level Bid packet (code=41, segment=2 NSE_FNO, securityId=54321)
        ByteBuffer depthBuf = ByteBuffer.allocate(12 + 16 * 20).order(ByteOrder.LITTLE_ENDIAN);
        depthBuf.putShort((short) (12 + 16 * 20));
        depthBuf.put((byte) DhanBinaryDecoder.CODE_TWENTY_BID);
        depthBuf.put((byte) 2);
        depthBuf.putInt(54321);
        depthBuf.putInt(1);
        for (int i = 0; i < 20; i++) {
            depthBuf.putDouble(24380.0 - i);
            depthBuf.putInt(1000 + i * 50);
            depthBuf.putInt(5 + i);
        }
        depthBuf.flip();

        var depthOpt = decoder.decodeTwentyDepthPacket(depthBuf, registry);
        assertTrue(depthOpt.isPresent());
        assertTrue(depthOpt.get().isBidSide());
        assertEquals(20, depthOpt.get().levels().size());
        assertEquals(24380.0, depthOpt.get().levels().get(0).price(), 0.01);
    }
}
