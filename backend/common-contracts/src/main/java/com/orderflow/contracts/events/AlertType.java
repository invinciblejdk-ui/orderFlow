package com.orderflow.contracts.events;

public enum AlertType {
    CALL_BUY,
    PUT_BUY,
    VELOCITY_BLAST_CALL,
    VELOCITY_BLAST_PUT,
    REVERSAL,
    LEAD_LAG_BREAKOUT,
    LARGE_ORDER,
    ICEBERG,
    ABSORPTION,
    LIQUIDITY_SWEEP
}
