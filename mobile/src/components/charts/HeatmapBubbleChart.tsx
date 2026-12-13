import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import Svg, { Circle, Line, Polyline, Rect } from 'react-native-svg';
import { THEME } from '../../constants/theme';
import {
  AutoTradeLevels,
  FlowHistoryPoint,
  HeatmapColumnDto,
  VolumeBubbleDto,
} from '../../types/orderflow';

interface HeatmapBubbleChartProps {
  heatmap: HeatmapColumnDto[];
  bubbles: VolumeBubbleDto[];
  history: FlowHistoryPoint[];
  levels?: AutoTradeLevels;
  showHeatmap?: boolean;
  showBubbles?: boolean;
  showSpot?: boolean;
  showLevels?: boolean;
  width?: number;
  height?: number;
}

export const HeatmapBubbleChart: React.FC<HeatmapBubbleChartProps> = ({
  heatmap,
  bubbles,
  history,
  levels,
  showHeatmap = true,
  showBubbles = true,
  showSpot = true,
  showLevels = true,
  width = 340,
  height = 240,
}) => {
  const prices: number[] = [];
  heatmap.forEach((col) => col.cells.forEach((c) => prices.push(c.price)));
  bubbles.forEach((b) => prices.push(b.price));
  history.forEach((h) => prices.push(h.spotPrice));

  if (prices.length === 0) {
    return (
      <View style={[styles.emptyBox, { height }]}>
        <Text style={styles.emptyText}>Waiting for live depth & volume bubbles...</Text>
      </View>
    );
  }

  const minPrice = Math.min(...prices);
  const maxPrice = Math.max(...prices);
  const priceSpan = Math.max(1e-6, maxPrice - minPrice);

  const toY = (price: number) => height - 14 - ((price - minPrice) / priceSpan) * (height - 28);

  const colCount = Math.max(1, heatmap.length);
  const colWidth = width / colCount;

  const spotSlice = history.slice(-60);
  const spotPoints = spotSlice
    .map((pt, i) => {
      const x = spotSlice.length <= 1 ? width / 2 : (i / (spotSlice.length - 1)) * width;
      return `${x.toFixed(1)},${toY(pt.spotPrice).toFixed(1)}`;
    })
    .join(' ');

  return (
    <View style={styles.wrapper}>
      <Svg width={width} height={height}>
        <Rect x={0} y={0} width={width} height={height} fill="#090D16" rx={8} />

        {/* Liquidity Heatmap Cells */}
        {showHeatmap &&
          heatmap.map((col, ci) =>
            col.cells.map((cell, ri) => (
              <Rect
                key={`${ci}-${ri}`}
                x={ci * colWidth}
                y={toY(cell.price) - 3}
                width={Math.max(2, colWidth)}
                height={6}
                fill={`rgba(245, 183, 0, ${(0.12 + cell.intensity * 0.65).toFixed(2)})`}
              />
            ))
          )}

        {/* Spot Index Dotted Line */}
        {showSpot && spotSlice.length > 1 && (
          <Polyline
            points={spotPoints}
            fill="none"
            stroke={THEME.spotDottedLine}
            strokeWidth={1.8}
            strokeDasharray="4,4"
          />
        )}

        {/* Automated Entry / Stop-Loss / Target Lines */}
        {showLevels && levels?.entry != null && (
          <Line
            x1={0}
            x2={width}
            y1={toY(levels.entry)}
            y2={toY(levels.entry)}
            stroke={THEME.whiteFlowLine}
            strokeWidth={1.2}
          />
        )}
        {showLevels && levels?.stopLoss != null && (
          <Line
            x1={0}
            x2={width}
            y1={toY(levels.stopLoss)}
            y2={toY(levels.stopLoss)}
            stroke={THEME.bearish}
            strokeWidth={1.3}
            strokeDasharray="3,3"
          />
        )}
        {showLevels && levels?.target != null && (
          <Line
            x1={0}
            x2={width}
            y1={toY(levels.target)}
            y2={toY(levels.target)}
            stroke={THEME.bullish}
            strokeWidth={1.3}
            strokeDasharray="3,3"
          />
        )}

        {/* Real-Time Volume Bubbles */}
        {showBubbles &&
          bubbles.slice(-35).map((b, idx, arr) => {
          const x = arr.length <= 1 ? width / 2 : (idx / (arr.length - 1)) * (width - 20) + 10;
          const r = b.isWhale ? 11 : Math.min(9, Math.max(3, 3 + b.valueCr * 0.8));
          const color = b.side === 'BUY' ? THEME.bullish : THEME.bearish;
          return (
            <Circle
              key={`b-${idx}`}
              cx={x}
              cy={toY(b.price)}
              r={r}
              fill={color}
              fillOpacity={0.55}
              stroke={b.isWhale ? THEME.goldWhaleLine : color}
              strokeWidth={b.isWhale ? 2 : 1}
            />
          );
        })}
      </Svg>
    </View>
  );
};

const styles = StyleSheet.create({
  wrapper: { alignItems: 'center', justifyContent: 'center' },
  emptyBox: {
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: '#090D16',
    borderRadius: 8,
  },
  emptyText: { color: THEME.textMuted, fontSize: 12 },
});
