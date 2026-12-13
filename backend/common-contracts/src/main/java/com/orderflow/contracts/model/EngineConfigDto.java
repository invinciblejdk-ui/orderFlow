package com.orderflow.contracts.model;

public record EngineConfigDto(
        double whaleThresholdCr,
        double velocityThresholdCr,
        long velocityWindowMs,
        long leadLagWindowMs,
        long antiWhipsawCooldownMs,
        int sequentialExpansionTicks,
        double liquidityWallMultiplier,
        String mode
) {
    public static EngineConfigDto defaults() {
        return new EngineConfigDto(10.0, 50.0, 3000L, 1500L, 8000L, 3, 3.0, "SIMULATOR");
    }
}
