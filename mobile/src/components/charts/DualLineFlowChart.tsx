import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import Svg, { Line, Polyline, Rect, Text as SvgText } from 'react-native-svg';
import { THEME } from '../../constants/theme';
import { FlowHistoryPoint } from '../../types/orderflow';

interface DualLineFlowChartProps {
  history: FlowHistoryPoint[];
  width?: number;
  height?: number;
}

/**
 * Renders Feature 1 & 2:
 * - Crore-based Y-axis with 0.00 Cr baseline
 * - White Line: Total Net Premium Flow (₹ Cr)
 * - Gold Line: Institutional Whale Flow (>= ₹10 Cr default)
 * - Sky Blue Dotted Line: Synchronized Spot Index overlay
 */
export const DualLineFlowChart: React.FC<DualLineFlowChartProps> = ({
  history,
  width = 340,
  height = 200,
}) => {
  const slice = history.slice(-80);
  if (slice.length < 2) {
    return (
      <View style={[styles.emptyBox, { height }]}>
        <Text style={styles.emptyText}>Collecting ₹ Crore flow points...</Text>
      </View>
    );
  }

  const flowValues = slice.flatMap((p) => [p.totalNetCr, p.whaleFlowCr, 0]);
  const maxAbsFlow = Math.max(10, ...flowValues.map((v) => Math.abs(v)));

  const spotValues = slice.map((p) => p.spotPrice);
  const minSpot = Math.min(...spotValues);
  const maxSpot = Math.max(...spotValues);
  const spotSpan = Math.max(1e-6, maxSpot - minSpot);

  const leftPad = 42;
  const plotWidth = Math.max(100, width - leftPad - 6);

  const flowToY = (cr: number) =>
    height / 2 - (cr / maxAbsFlow) * (height / 2 - 16);
  const spotToY = (spot: number) =>
    height - 16 - ((spot - minSpot) / spotSpan) * (height - 32);

  const mapPoints = (extractor: (p: FlowHistoryPoint) => number, yMapper: (v: number) => number) =>
    slice
      .map((pt, i) => {
        const x = leftPad + (i / (slice.length - 1)) * plotWidth;
        return `${x.toFixed(1)},${yMapper(extractor(pt)).toFixed(1)}`;
      })
      .join(' ');

  return (
    <View style={styles.wrapper}>
      <Svg width={width} height={height}>
        <Rect x={0} y={0} width={width} height={height} fill="#090D16" rx={8} />

        {/* Crore-based Y-Axis Labels */}
        <SvgText x={4} y={16} fill={THEME.textMuted} fontSize={9}>
          +{maxAbsFlow.toFixed(0)}Cr
        </SvgText>
        <SvgText x={4} y={flowToY(0) + 3} fill={THEME.textPrimary} fontSize={9}>
          0Cr
        </SvgText>
        <SvgText x={4} y={height - 6} fill={THEME.textMuted} fontSize={9}>
          -{maxAbsFlow.toFixed(0)}Cr
        </SvgText>

        {/* 0.00 Cr Baseline */}
        <Line
          x1={leftPad}
          x2={width}
          y1={flowToY(0)}
          y2={flowToY(0)}
          stroke="#4B5563"
          strokeWidth={1}
          strokeDasharray="4,4"
        />

        {/* Underlying Spot Dotted Overlay */}
        <Polyline
          points={mapPoints((p) => p.spotPrice, spotToY)}
          fill="none"
          stroke={THEME.spotDottedLine}
          strokeWidth={1.3}
          strokeDasharray="3,4"
        />

        {/* White Line: Total Net Premium Flow */}
        <Polyline
          points={mapPoints((p) => p.totalNetCr, flowToY)}
          fill="none"
          stroke={THEME.whiteFlowLine}
          strokeWidth={2}
        />

        {/* Gold Line: Institutional Whale Flow */}
        <Polyline
          points={mapPoints((p) => p.whaleFlowCr, flowToY)}
          fill="none"
          stroke={THEME.goldWhaleLine}
          strokeWidth={2.2}
        />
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
