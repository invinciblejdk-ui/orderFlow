package com.orderflow.contracts.model;

public record DepthLevel(
        double price,
        long qty,
        int orders,
        boolean isWall
) {}
