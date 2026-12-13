import React from 'react';
import { FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { INSTRUMENTS } from '../constants/instruments';
import { THEME } from '../constants/theme';
import { useTradingStore } from '../store/useTradingStore';
import { AppIcon } from '../components/common/AppIcon';

export const WatchlistScreen: React.FC<{ navigation: any }> = ({ navigation }) => {
  const framesBySymbol = useTradingStore((s) => s.framesBySymbol);
  const summariesBySymbol = useTradingStore((s) => s.summariesBySymbol);
  const setActiveSymbol = useTradingStore((s) => s.setActiveSymbol);

  return (
    <View style={styles.container}>
      <FlatList
        data={INSTRUMENTS}
        keyExtractor={(item) => item.symbol}
        contentContainerStyle={styles.list}
        renderItem={({ item }) => {
          const frame = framesBySymbol[item.symbol];
          const summary = summariesBySymbol[item.symbol];
          const spot = frame?.spotPrice ?? summary?.spotPrice;
          const netCr = frame?.flow.totalNetCr ?? summary?.totalNetCr ?? 0;
          const whaleCr = frame?.flow.whaleFlowCr ?? summary?.whaleFlowCr ?? 0;
          const velCr = frame?.flow.velocity3sCr ?? summary?.velocity3sCr ?? 0;

          return (
            <TouchableOpacity
              style={styles.card}
              onPress={() => {
                setActiveSymbol(item.symbol);
                navigation.navigate('OrderFlow');
              }}
            >
              <View style={styles.row}>
                <View>
                  <Text style={styles.symbol}>{item.symbol}</Text>
                  <Text style={styles.meta}>
                    {item.segment} · {item.maxDepthLevels}-Level Depth
                  </Text>
                </View>
                <Text style={styles.spot}>{spot != null ? spot.toFixed(2) : '--'}</Text>
              </View>

              <View style={styles.metricsRow}>
                <Text style={styles.metricWhite}>Net: ₹{netCr.toFixed(2)} Cr</Text>
                <View style={styles.inlineIcon}>
                  <AppIcon name="whale" size={14} color={THEME.goldWhaleLine} />
                  <Text style={styles.metricGold}>₹{whaleCr.toFixed(2)} Cr</Text>
                </View>
                <View style={styles.inlineIcon}>
                  <AppIcon name="velocityBlast" size={14} color={THEME.spotDottedLine} />
                  <Text style={styles.metricVel}>3s: ₹{velCr.toFixed(1)} Cr</Text>
                </View>
              </View>
            </TouchableOpacity>
          );
        }}
      />
    </View>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: THEME.bgPrimary },
  list: { padding: 12, gap: 10 },
  card: {
    backgroundColor: THEME.bgCard,
    borderRadius: 12,
    padding: 14,
    borderWidth: 1,
    borderColor: THEME.border,
    gap: 10,
  },
  row: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  symbol: { color: THEME.textPrimary, fontSize: 16, fontWeight: '800' },
  meta: { color: THEME.textMuted, fontSize: 11, marginTop: 2 },
  spot: { color: THEME.spotDottedLine, fontSize: 18, fontWeight: '700' },
  metricsRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  inlineIcon: { flexDirection: 'row', alignItems: 'center', gap: 4 },
  metricWhite: { color: THEME.whiteFlowLine, fontSize: 12, fontWeight: '600' },
  metricGold: { color: THEME.goldWhaleLine, fontSize: 12, fontWeight: '700' },
  metricVel: { color: THEME.spotDottedLine, fontSize: 12, fontWeight: '600' },
});
