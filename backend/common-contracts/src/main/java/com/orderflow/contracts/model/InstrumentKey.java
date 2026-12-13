package com.orderflow.contracts.model;

/**
 * Fixed set of 7 supported derivatives instruments.
 * Shared across all microservices to enforce strict context isolation.
 */
public enum InstrumentKey {
    NIFTY("NIFTY 50", "NSE_FNO", "IDX_I", "13", 20, 75, 0.05, 24350.0),
    BANKNIFTY("BANK NIFTY", "NSE_FNO", "IDX_I", "25", 20, 30, 0.05, 52100.0),
    FINNIFTY("FIN NIFTY", "NSE_FNO", "IDX_I", "27", 20, 65, 0.05, 23800.0),
    SENSEX("BSE SENSEX", "BSE_FNO", "IDX_I", "51", 5, 20, 0.05, 80250.0),
    BANKEX("BSE BANKEX", "BSE_FNO", "IDX_I", "69", 5, 30, 0.05, 59400.0),
    CRUDEOIL("MCX CRUDE OIL", "MCX_COMM", "MCX_COMM", "CRUDEOIL_FUT", 5, 100, 1.0, 6080.0),
    NATURALGAS("MCX NATURAL GAS", "MCX_COMM", "MCX_COMM", "NATGAS_FUT", 5, 1250, 0.10, 265.0);

    private final String displayName;
    private final String defaultSegment;
    private final String spotSegment;
    private final String defaultSpotSecurityId;
    private final int guaranteedDepthLevels;
    private final int defaultLotSize;
    private final double tickSize;
    private final double referenceSpot;

    InstrumentKey(
            String displayName,
            String defaultSegment,
            String spotSegment,
            String defaultSpotSecurityId,
            int guaranteedDepthLevels,
            int defaultLotSize,
            double tickSize,
            double referenceSpot) {
        this.displayName = displayName;
        this.defaultSegment = defaultSegment;
        this.spotSegment = spotSegment;
        this.defaultSpotSecurityId = defaultSpotSecurityId;
        this.guaranteedDepthLevels = guaranteedDepthLevels;
        this.defaultLotSize = defaultLotSize;
        this.tickSize = tickSize;
        this.referenceSpot = referenceSpot;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDefaultSegment() {
        return defaultSegment;
    }

    public String getSpotSegment() {
        return spotSegment;
    }

    public String getDefaultSpotSecurityId() {
        return defaultSpotSecurityId;
    }

    public int getGuaranteedDepthLevels() {
        return guaranteedDepthLevels;
    }

    public int getDefaultLotSize() {
        return defaultLotSize;
    }

    public double getTickSize() {
        return tickSize;
    }

    public double getReferenceSpot() {
        return referenceSpot;
    }
}
