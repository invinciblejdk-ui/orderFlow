package com.orderflow.contracts.events;

import com.orderflow.contracts.model.AggressorSide;
import com.orderflow.contracts.model.DepthLevel;
import com.orderflow.contracts.model.InstrumentKey;
import java.util.List;

/**
 * Throttled real-time frame pushed over WebSocket to React Native clients via API Gateway.
 */
public record MarketFrame(
        String type,
        InstrumentKey symbol,
        long timestampMs,
        double spotPrice,
        double leadLagDeltaSec,
        boolean leadLagBreakout,
        FlowSnapshot flow,
        AutoTradeLevels levels,
        long cvd,
        DomSnapshot dom,
        DepthDiffSummary depthDiff,
        VolumeProfileDto volumeProfile,
        List<VolumeBubbleDto> recentBubbles,
        List<HeatmapColumnDto> recentHeatmap,
        List<TradePrintDto> recentTape
) {
    public record FlowSnapshot(
            double totalNetCr,
            double whaleFlowCr,
            double callNetCr,
            double putNetCr,
            double velocity3sCr
    ) {}

    public record AutoTradeLevels(
            Double entry,
            Double stopLoss,
            Double target,
            Double bidWallPrice,
            Double askWallPrice
    ) {}

    public record DomSnapshot(
            List<DepthLevel> bids,
            List<DepthLevel> asks
    ) {}

    public record DepthDiffSummary(
            long addedQty,
            long modifiedQty,
            long cancelledQty
    ) {}

    public record VolumeBubbleDto(
            long timestampMs,
            double price,
            long qty,
            double valueCr,
            AggressorSide side,
            boolean isWhale
    ) {}

    public record VolumeProfileBucketDto(
            double price,
            long buyVol,
            long sellVol,
            long totalVol
    ) {}

    public record VolumeProfileDto(
            double pocPrice,
            double vahPrice,
            double valPrice,
            List<VolumeProfileBucketDto> buckets
    ) {}

    public record HeatmapCellDto(
            double price,
            double intensity
    ) {}

    public record HeatmapColumnDto(
            long timestampMs,
            List<HeatmapCellDto> cells
    ) {}

    public record TradePrintDto(
            long timestampMs,
            String contractLabel,
            double price,
            long qty,
            double valueCr,
            AggressorSide side,
            boolean isLarge,
            boolean isWhale
    ) {}
}
