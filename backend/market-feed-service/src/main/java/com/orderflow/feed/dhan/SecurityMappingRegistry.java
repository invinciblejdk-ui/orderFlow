package com.orderflow.feed.dhan;

import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.OptionType;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Maps DhanHQ (exchangeSegmentCode, securityId) pairs to the 7 isolated InstrumentKeys.
 */
@Component
public class SecurityMappingRegistry {

    public record MappedSecurity(
            InstrumentKey symbol,
            OptionType optionType,
            String label,
            int exchangeSegmentCode,
            String securityId
    ) {}

    private final Map<String, MappedSecurity> bySegmentAndId = new ConcurrentHashMap<>();

    public SecurityMappingRegistry() {
        // Default Spot Indices (IDX_I = 0)
        register(InstrumentKey.NIFTY, OptionType.SPOT, "NIFTY SPOT", 0, "13");
        register(InstrumentKey.BANKNIFTY, OptionType.SPOT, "BANKNIFTY SPOT", 0, "25");
        register(InstrumentKey.FINNIFTY, OptionType.SPOT, "FINNIFTY SPOT", 0, "27");
        register(InstrumentKey.SENSEX, OptionType.SPOT, "SENSEX SPOT", 0, "51");
        register(InstrumentKey.BANKEX, OptionType.SPOT, "BANKEX SPOT", 0, "69");
    }

    public void register(
            InstrumentKey symbol,
            OptionType optionType,
            String label,
            int segmentCode,
            String securityId) {
        String key = segmentCode + ":" + securityId;
        bySegmentAndId.put(key, new MappedSecurity(symbol, optionType, label, segmentCode, securityId));
    }

    public Optional<MappedSecurity> lookup(int segmentCode, String securityId) {
        return Optional.ofNullable(bySegmentAndId.get(segmentCode + ":" + securityId));
    }
}
