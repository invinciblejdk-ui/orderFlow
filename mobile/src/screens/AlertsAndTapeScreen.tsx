import React, { useState } from 'react';
import { FlatList, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { THEME } from '../constants/theme';
import { useTradingStore } from '../store/useTradingStore';

export const AlertsAndTapeScreen: React.FC = () => {
  const [tab, setTab] = useState<'ALERTS' | 'TAPE'>('ALERTS');
  const alerts = useTradingStore((s) => s.alerts);
  const rawTape = useTradingStore((s) => s.framesBySymbol[s.activeSymbol]?.recentTape);
  const tape = rawTape ?? [];
  const activeSymbol = useTradingStore((s) => s.activeSymbol);

  return (
    <View style={styles.container}>
      <View style={styles.segmentRow}>
        <TouchableOpacity
          style={[styles.segmentBtn, tab === 'ALERTS' && styles.segmentActive]}
          onPress={() => setTab('ALERTS')}
        >
          <Text style={styles.segmentText}>Institutional Alerts ({alerts.length})</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.segmentBtn, tab === 'TAPE' && styles.segmentActive]}
          onPress={() => setTab('TAPE')}
        >
          <Text style={styles.segmentText}>{activeSymbol} Time & Sales</Text>
        </TouchableOpacity>
      </View>

      {tab === 'ALERTS' ? (
        <FlatList
          data={alerts}
          keyExtractor={(item) => item.id}
          contentContainerStyle={styles.list}
          ListEmptyComponent={
            <Text style={styles.empty}>
              Waiting for CALL/PUT BUY, Velocity Blast (₹50 Cr), or Iceberg/Absorption alerts...
            </Text>
          }
          renderItem={({ item }) => (
            <View style={styles.card}>
              <View style={styles.row}>
                <Text style={styles.type}>
                  {item.symbol} · {item.alertType}
                </Text>
                <Text style={styles.flow}>₹{item.flowCr.toFixed(2)} Cr</Text>
              </View>
              <Text style={styles.msg}>{item.message}</Text>
            </View>
          )}
        />
      ) : (
        <FlatList
          data={tape}
          keyExtractor={(item, idx) => `${item.timestampMs}-${idx}`}
          contentContainerStyle={styles.list}
          ListEmptyComponent={<Text style={styles.empty}>Waiting for Time & Sales prints...</Text>}
          renderItem={({ item }) => (
            <View style={[styles.card, item.isWhale && styles.whaleCard]}>
              <View style={styles.row}>
                <Text
                  style={{
                    color: item.side === 'BUY' ? THEME.bullish : THEME.bearish,
                    fontWeight: '700',
                    fontSize: 12,
                  }}
                >
                  {item.side} · {item.contractLabel}
                </Text>
                <Text style={styles.flow}>₹{item.valueCr.toFixed(2)} Cr</Text>
              </View>
              <Text style={styles.msg}>
                Price: {item.price.toFixed(2)} · Qty: {item.qty}
                {item.isWhale ? ' · WHALE' : item.isLarge ? ' · LARGE' : ''}
              </Text>
            </View>
          )}
        />
      )}
    </View>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: THEME.bgPrimary },
  segmentRow: { flexDirection: 'row', gap: 8, padding: 12, paddingBottom: 4 },
  segmentBtn: {
    flex: 1,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: THEME.bgCard,
    borderWidth: 1,
    borderColor: THEME.border,
    alignItems: 'center',
  },
  segmentActive: { borderColor: THEME.goldWhaleLine },
  segmentText: { color: THEME.textPrimary, fontSize: 12, fontWeight: '700' },
  list: { padding: 12, gap: 8 },
  empty: { color: THEME.textMuted, textAlign: 'center', marginTop: 40, paddingHorizontal: 20 },
  card: {
    backgroundColor: THEME.bgCard,
    borderRadius: 10,
    padding: 12,
    borderWidth: 1,
    borderColor: THEME.border,
    gap: 4,
  },
  whaleCard: { borderColor: THEME.goldWhaleLine },
  row: { flexDirection: 'row', justifyContent: 'space-between' },
  type: { color: THEME.goldWhaleLine, fontSize: 13, fontWeight: '700' },
  flow: { color: THEME.textPrimary, fontSize: 13, fontWeight: '700' },
  msg: { color: THEME.textMuted, fontSize: 12 },
});
