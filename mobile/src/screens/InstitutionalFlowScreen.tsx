import React from 'react';
import { ScrollView, StyleSheet, Text, useWindowDimensions, View } from 'react-native';
import { DualLineFlowChart } from '../components/charts/DualLineFlowChart';
import { AppIcon } from '../components/common/AppIcon';
import { InstrumentSwitcherBar } from '../components/common/InstrumentSwitcherBar';
import { THEME } from '../constants/theme';
import { useTradingStore } from '../store/useTradingStore';

export const InstitutionalFlowScreen: React.FC = () => {
  const { width } = useWindowDimensions();
  const chartWidth = Math.max(280, width - 48);

  const activeSymbol = useTradingStore((s) => s.activeSymbol);
  const frame = useTradingStore((s) => s.framesBySymbol[s.activeSymbol]);
  const rawHistory = useTradingStore((s) => s.flowHistoryBySymbol[s.activeSymbol]);
  const history = rawHistory ?? [];
  const whaleThreshold = useTradingStore((s) => s.whaleThresholdCr);
  const velocityThreshold = useTradingStore((s) => s.velocityThresholdCr);

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <InstrumentSwitcherBar />

      <View style={styles.card}>
        <Text style={styles.heading}>
          {activeSymbol} · Dual-Line Premium Flow (₹ Crores)
        </Text>
        <DualLineFlowChart history={history} width={chartWidth} height={220} />

        <View style={styles.statRow}>
          <Text style={styles.whiteLabel}>
            White (Total Net): ₹{(frame?.flow.totalNetCr ?? 0).toFixed(2)} Cr
          </Text>
        </View>
        <View style={styles.statRow}>
          <AppIcon name="whale" size={16} color={THEME.goldWhaleLine} />
          <Text style={styles.goldLabel}>
            Gold (Whale ≥ ₹{whaleThreshold} Cr): ₹{(frame?.flow.whaleFlowCr ?? 0).toFixed(2)} Cr
          </Text>
        </View>
        <View style={styles.splitRow}>
          <Text style={styles.ceText}>
            CE Flow: ₹{(frame?.flow.callNetCr ?? 0).toFixed(2)} Cr
          </Text>
          <Text style={styles.peText}>
            PE Flow: ₹{(frame?.flow.putNetCr ?? 0).toFixed(2)} Cr
          </Text>
        </View>
        <View style={styles.statRow}>
          <AppIcon name="spotLeadLag" size={16} color={THEME.spotDottedLine} />
          <Text style={styles.spotLabel}>
            Spot Lead-Lag: {(frame?.leadLagDeltaSec ?? 0).toFixed(2)}s{' '}
            {frame?.leadLagBreakout ? '(BREAKOUT LEAD)' : ''}
          </Text>
        </View>
        <View style={styles.statRow}>
          <AppIcon name="velocityBlast" size={16} color={THEME.bullish} />
          <Text style={styles.velLabel}>
            3s Velocity (Blast ≥ ₹{velocityThreshold} Cr): ₹{(frame?.flow.velocity3sCr ?? 0).toFixed(2)} Cr
          </Text>
        </View>
      </View>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: THEME.bgPrimary },
  content: { paddingBottom: 20 },
  card: {
    margin: 12,
    padding: 14,
    borderRadius: 12,
    backgroundColor: THEME.bgCard,
    borderWidth: 1,
    borderColor: THEME.border,
    gap: 10,
  },
  heading: { color: THEME.textPrimary, fontSize: 15, fontWeight: '700' },
  statRow: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  splitRow: { flexDirection: 'row', justifyContent: 'space-between' },
  whiteLabel: { color: THEME.whiteFlowLine, fontSize: 13, fontWeight: '600' },
  goldLabel: { color: THEME.goldWhaleLine, fontSize: 13, fontWeight: '700' },
  ceText: { color: THEME.bullish, fontSize: 12, fontWeight: '700' },
  peText: { color: THEME.bearish, fontSize: 12, fontWeight: '700' },
  spotLabel: { color: THEME.spotDottedLine, fontSize: 13, fontWeight: '600' },
  velLabel: { color: THEME.bullish, fontSize: 13, fontWeight: '700' },
});
