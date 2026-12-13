import React from 'react';
import { FlatList, StyleSheet, Text, View } from 'react-native';
import { InstrumentSwitcherBar } from '../components/common/InstrumentSwitcherBar';
import { VolumeProfileView } from '../components/dom/VolumeProfileView';
import { THEME } from '../constants/theme';
import { useTradingStore } from '../store/useTradingStore';

export const DomAndProfileScreen: React.FC = () => {
  const activeSymbol = useTradingStore((s) => s.activeSymbol);
  const frame = useTradingStore((s) => s.framesBySymbol[s.activeSymbol]);

  const asks = frame?.dom.asks ?? [];
  const bids = frame?.dom.bids ?? [];
  const diff = frame?.depthDiff;

  return (
    <View style={styles.container}>
      <InstrumentSwitcherBar />

      <View style={styles.header}>
        <Text style={styles.title}>{activeSymbol} · DOM & Volume Profile</Text>
        <Text style={styles.diff}>
          +Add {diff?.addedQty ?? 0} | ~Mod {diff?.modifiedQty ?? 0} | -Cxl {diff?.cancelledQty ?? 0}
        </Text>
      </View>

      <View style={styles.profileBox}>
        <VolumeProfileView profile={frame?.volumeProfile} />
      </View>

      <View style={styles.columns}>
        <FlatList
          data={bids}
          keyExtractor={(_, idx) => `bid-${idx}`}
          ListHeaderComponent={<Text style={styles.bidHeader}>BIDS ({bids.length}L)</Text>}
          renderItem={({ item }) => (
            <View style={[styles.levelRow, item.isWall && styles.wallRow]}>
              <Text style={styles.bidPrice}>{item.price.toFixed(2)}</Text>
              <Text style={styles.qty}>{item.qty}</Text>
            </View>
          )}
        />
        <FlatList
          data={asks}
          keyExtractor={(_, idx) => `ask-${idx}`}
          ListHeaderComponent={<Text style={styles.askHeader}>ASKS ({asks.length}L)</Text>}
          renderItem={({ item }) => (
            <View style={[styles.levelRow, item.isWall && styles.wallRow]}>
              <Text style={styles.askPrice}>{item.price.toFixed(2)}</Text>
              <Text style={styles.qty}>{item.qty}</Text>
            </View>
          )}
        />
      </View>
    </View>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: THEME.bgPrimary },
  header: { paddingHorizontal: 14, paddingVertical: 6, gap: 2 },
  title: { color: THEME.textPrimary, fontSize: 14, fontWeight: '700' },
  diff: { color: THEME.textMuted, fontSize: 11 },
  profileBox: { paddingHorizontal: 12, marginBottom: 8 },
  columns: { flex: 1, flexDirection: 'row', gap: 8, paddingHorizontal: 12 },
  bidHeader: { color: THEME.bullish, fontWeight: '700', marginBottom: 6, fontSize: 12 },
  askHeader: { color: THEME.bearish, fontWeight: '700', marginBottom: 6, fontSize: 12 },
  levelRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    paddingVertical: 5,
    paddingHorizontal: 8,
    backgroundColor: THEME.bgCard,
    borderBottomWidth: 1,
    borderBottomColor: THEME.border,
  },
  wallRow: { borderLeftWidth: 3, borderLeftColor: THEME.wallHighlight },
  bidPrice: { color: THEME.bullish, fontWeight: '600', fontSize: 12 },
  askPrice: { color: THEME.bearish, fontWeight: '600', fontSize: 12 },
  qty: { color: THEME.textPrimary, fontSize: 12 },
});
