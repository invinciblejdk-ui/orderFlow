export type InstrumentSymbol =
  | 'NIFTY'
  | 'BANKNIFTY'
  | 'FINNIFTY'
  | 'SENSEX'
  | 'BANKEX'
  | 'CRUDEOIL'
  | 'NATURALGAS';

export type AggressorSide = 'BUY' | 'SELL';

export interface DepthLevel {
  price: number;
  qty: number;
  orders: number;
  isWall: boolean;
}

export interface InstitutionalFlowSnapshot {
  totalNetCr: number;    // White line (₹ Crores, 0 baseline)
  whaleFlowCr: number;   // Gold line (₹10+ Cr default threshold)
  callNetCr: number;
  putNetCr: number;
  velocity3sCr: number;  // 3-second rolling acceleration (₹50+ Cr blast)
}

export interface AutoTradeLevels {
  entry: number | null;
  stopLoss: number | null;
  target: number | null;
  bidWallPrice: number | null;
  askWallPrice: number | null;
}

export interface DepthDiffSummary {
  addedQty: number;
  modifiedQty: number;
  cancelledQty: number;
}

export interface VolumeBubbleDto {
  timestampMs: number;
  price: number;
  qty: number;
  valueCr: number;
  side: AggressorSide;
  isWhale: boolean;
}

export interface VolumeProfileBucketDto {
  price: number;
  buyVol: number;
  sellVol: number;
  totalVol: number;
}

export interface VolumeProfileDto {
  pocPrice: number;
  vahPrice: number;
  valPrice: number;
  buckets: VolumeProfileBucketDto[];
}

export interface HeatmapCellDto {
  price: number;
  intensity: number;
}

export interface HeatmapColumnDto {
  timestampMs: number;
  cells: HeatmapCellDto[];
}

export interface TradePrintDto {
  timestampMs: number;
  contractLabel: string;
  price: number;
  qty: number;
  valueCr: number;
  side: AggressorSide;
  isLarge: boolean;
  isWhale: boolean;
}

export interface MarketFrame {
  type: 'MARKET_FRAME';
  symbol: InstrumentSymbol;
  timestampMs: number;
  spotPrice: number;
  leadLagDeltaSec: number;
  leadLagBreakout: boolean;
  flow: InstitutionalFlowSnapshot;
  levels: AutoTradeLevels;
  cvd: number;
  dom: {
    bids: DepthLevel[];
    asks: DepthLevel[];
  };
  depthDiff: DepthDiffSummary;
  volumeProfile: VolumeProfileDto;
  recentBubbles: VolumeBubbleDto[];
  recentHeatmap: HeatmapColumnDto[];
  recentTape: TradePrintDto[];
}

export type AlertType =
  | 'CALL_BUY'
  | 'PUT_BUY'
  | 'VELOCITY_BLAST_CALL'
  | 'VELOCITY_BLAST_PUT'
  | 'REVERSAL'
  | 'LEAD_LAG_BREAKOUT'
  | 'LARGE_ORDER'
  | 'ICEBERG'
  | 'ABSORPTION'
  | 'LIQUIDITY_SWEEP';

export interface AlertEvent {
  type: 'ALERT_EVENT';
  id: string;
  symbol: InstrumentSymbol;
  alertType: AlertType;
  timestampMs: number;
  price: number;
  flowCr: number;
  message: string;
}

export interface FlowHistoryPoint {
  timestampMs: number;
  totalNetCr: number;
  whaleFlowCr: number;
  spotPrice: number;
}

export interface InstrumentSummaryDto {
  symbol: InstrumentSymbol;
  displayName: string;
  exchangeSegment: string;
  maxDepthLevels: number;
  spotPrice: number;
  totalNetCr: number;
  whaleFlowCr: number;
  velocity3sCr: number;
  cvd: number;
  timestampMs: number;
}
