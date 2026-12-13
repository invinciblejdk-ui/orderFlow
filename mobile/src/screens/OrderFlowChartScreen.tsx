import React, { useState } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, useWindowDimensions, View } from 'react-native';
import { VelocityBlastBanner } from '../components/alerts/VelocityBlastBanner';
import { DualLineFlowChart } from '../components/charts/DualLineFlowChart';
import { HeatmapBubbleChart } from '../components/charts/HeatmapBubbleChart';
import { InstrumentSwitcherBar } from '../components/common/InstrumentSwitcherBar';
import { THEME } from '../constants/theme';
import { useTradingStore } from '../store/useTradingStore';

export const OrderFlowChartScreen: React.FC = () => {
  const { width } = useWindowDimensions();
  const chartWidth = Math.max(280, width - 48);

  const [showHeatmap, setShowHeatmap] = useState(true);
  const [showBubbles, setShowBubbles] = useState(true);
  const [showSpot, setShowSpot] = useState(true);
  const [showLevels, setShowLevels] = useState(true);

  const activeSymbol = useTradingStore((s) => s.activeSymbol);
  const frame = useTradingStore((s) => s.framesBySymbol[s.activeSymbol]);
  const rawHistory = useTradingStore((s) => s.flowHistoryBySymbol[s.activeSymbol]);
  const history = rawHistory ?? [];

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <InstrumentSwitcherBar />
      <VelocityBlastBanner />

      <View style={styles.card}>
        <View style={styles.headerRow}>
          <Text style={styles.title}>{activeSymbol} · Heatmap & Bubbles</Text>
          <Text style={styles.spot}>Spot: {frame ? frame.spotPrice.toFixed(2) : '--'}</Text>
        </View>

        <View style={styles.toolsRow}>
          {[
            { label: 'Heatmap', active: showHeatmap, toggle: () => setShowHeatmap((v) => !v) },
            { label: 'Bubbles', active: showBubbles, toggle: () => setShowBubbles((v) => !v) },
            { label: 'Spot', active: showSpot, toggle: () => setShowSpot((v) => !v) },
            { label: 'Auto Levels', active: showLevels, toggle: () => setShowLevels((v) => !v) },
          ].map((tool) => (
            <TouchableOpacity
              key={tool.label}
              onPress={tool.toggle}
              style={[styles.toolChip, tool.active && styles.toolChipActive]}
            >
              <Text style={[styles.toolText, tool.active && styles.toolTextActive]}>
                {tool.label}
              </Text>
            </TouchableOpacity>
          ))}
        </View>

        <HeatmapBubbleChart
          heatmap={frame?.recentHeatmap ?? []}
          bubbles={frame?.recentBubbles ?? []}
          history={history}
          levels={frame?.levels}
          showHeatmap={showHeatmap}
          showBubbles={showBubbles}
          showSpot={showSpot}
          showLevels={showLevels}
          width={chartWidth}
          height={230}
        />

        <View style={styles.levelsRow}>
          <Text style={styles.entry}>Entry: {frame?.levels.entry?.toFixed(2) ?? '--'}</Text>
          <Text style={styles.sl}>SL: {frame?.levels.stopLoss?.toFixed(2) ?? '--'}</Text>
          <Text style={styles.target}>Target: {frame?.levels.target?.toFixed(2) ?? '--'}</Text>
          <Text style={styles.cvd}>CVD: {frame?.cvd ?? 0}</Text>
        </View>
      </View>

      <View style={styles.card}>
        <Text style={styles.title}>Premium Flow (White) vs Whale Flow (Gold)</Text>
        <DualLineFlowChart history={history} width={chartWidth} height={160} />
      </View>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: THEME.bgPrimary },
  content: { paddingBottom: 20, gap: 10 },
  card: {
    marginHorizontal: 12,
    padding: 12,
    borderRadius: 12,
    backgroundColor: THEME.bgCard,
    borderWidth: 1,
    borderColor: THEME.border,
    gap: 10,
  },
  headerRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  title: { color: THEME.textPrimary, fontSize: 14, fontWeight: '700' },
  spot: { color: THEME.spotDottedLine, fontSize: 13, fontWeight: '700' },
  toolsRow: { flexDirection: 'row', gap: 6, flexWrap: 'wrap' },
  toolChip: {
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 6,
    backgroundColor: THEME.bgPrimary,
    borderWidth: 1,
    borderColor: THEME.border,
  },
  toolChipActive: { borderColor: THEME.spotDottedLine, backgroundColor: '#17253B' },
  toolText: { color: THEME.textMuted, fontSize: 11, fontWeight: '600' },
  toolTextActive: { color: THEME.textPrimary },
  levelsRow: { flexDirection: 'row', justifyContent: 'space-between', flexWrap: 'wrap', gap: 6 },
  entry: { color: THEME.textPrimary, fontSize: 12, fontWeight: '700' },
  sl: { color: THEME.bearish, fontSize: 12, fontWeight: '700' },
  target: { color: THEME.bullish, fontSize: 12, fontWeight: '700' },
  cvd: { color: THEME.textMuted, fontSize: 12, fontWeight: '600' },
});
