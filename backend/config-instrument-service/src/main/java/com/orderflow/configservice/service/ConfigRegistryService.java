package com.orderflow.configservice.service;

import com.orderflow.contracts.model.EngineConfigDto;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.contracts.model.InstrumentMetaDto;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;

@Service
public class ConfigRegistryService {

    private final AtomicReference<EngineConfigDto> currentConfig =
            new AtomicReference<>(EngineConfigDto.defaults());

    public List<InstrumentMetaDto> getAllInstruments() {
        return Arrays.stream(InstrumentKey.values())
                .map(k -> new InstrumentMetaDto(
                        k,
                        k.getDisplayName(),
                        k.getDefaultSegment(),
                        k.getSpotSegment(),
                        k.getGuaranteedDepthLevels(),
                        k.getDefaultLotSize(),
                        k.getTickSize()))
                .toList();
    }

    public EngineConfigDto getConfig() {
        return currentConfig.get();
    }

    public EngineConfigDto updateConfig(EngineConfigDto patch) {
        return currentConfig.updateAndGet(prev -> new EngineConfigDto(
                patch.whaleThresholdCr() > 0 ? patch.whaleThresholdCr() : prev.whaleThresholdCr(),
                patch.velocityThresholdCr() > 0 ? patch.velocityThresholdCr() : prev.velocityThresholdCr(),
                patch.velocityWindowMs() > 0 ? patch.velocityWindowMs() : prev.velocityWindowMs(),
                patch.leadLagWindowMs() > 0 ? patch.leadLagWindowMs() : prev.leadLagWindowMs(),
                patch.antiWhipsawCooldownMs() >= 0 ? patch.antiWhipsawCooldownMs() : prev.antiWhipsawCooldownMs(),
                patch.sequentialExpansionTicks() > 0 ? patch.sequentialExpansionTicks() : prev.sequentialExpansionTicks(),
                patch.liquidityWallMultiplier() > 0 ? patch.liquidityWallMultiplier() : prev.liquidityWallMultiplier(),
                (patch.mode() != null && !patch.mode().isBlank()) ? patch.mode().toUpperCase() : prev.mode()
        ));
    }
}
