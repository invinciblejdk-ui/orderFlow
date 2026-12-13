import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { THEME } from '../../constants/theme';
import { VolumeProfileDto } from '../../types/orderflow';

interface VolumeProfileViewProps {
  profile?: VolumeProfileDto;
}

export const VolumeProfileView: React.FC<VolumeProfileViewProps> = ({ profile }) => {
  if (!profile || profile.buckets.length === 0) {
    return (
      <View style={styles.container}>
        <Text style={styles.muted}>Volume Profile building...</Text>
      </View>
    );
  }

  const maxTotal = Math.max(1, ...profile.buckets.map((b) => b.totalVol));
  const topBuckets = [...profile.buckets].slice(-8).reverse();

  return (
    <View style={styles.container}>
      <View style={styles.summaryRow}>
        <Text style={styles.poc}>POC: {profile.pocPrice.toFixed(2)}</Text>
        <Text style={styles.va}>
          VA: {profile.valPrice.toFixed(2)} – {profile.vahPrice.toFixed(2)}
        </Text>
      </View>

      {topBuckets.map((b) => {
        const pct = Math.max(6, Math.round((b.totalVol / maxTotal) * 100));
        const isPoc = Math.abs(b.price - profile.pocPrice) < 0.01;
        return (
          <View key={b.price} style={styles.row}>
            <Text style={[styles.price, isPoc && styles.poc]}>{b.price.toFixed(1)}</Text>
            <View style={styles.barTrack}>
              <View
                style={[
                  styles.barFill,
                  {
                    width: `${pct}%`,
                    backgroundColor: b.buyVol >= b.sellVol ? THEME.bullish : THEME.bearish,
                  },
                ]}
              />
            </View>
            <Text style={styles.vol}>{b.totalVol}</Text>
          </View>
        );
      })}
    </View>
  );
};

const styles = StyleSheet.create({
  container: {
    backgroundColor: THEME.bgCard,
    borderRadius: 10,
    padding: 10,
    borderWidth: 1,
    borderColor: THEME.border,
    gap: 5,
  },
  muted: { color: THEME.textMuted, fontSize: 12 },
  summaryRow: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 4 },
  poc: { color: THEME.goldWhaleLine, fontSize: 12, fontWeight: '700' },
  va: { color: THEME.textMuted, fontSize: 11 },
  row: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  price: { width: 64, color: THEME.textPrimary, fontSize: 11 },
  barTrack: { flex: 1, height: 8, backgroundColor: '#090D16', borderRadius: 4, overflow: 'hidden' },
  barFill: { height: 8, borderRadius: 4 },
  vol: { width: 52, textAlign: 'right', color: THEME.textMuted, fontSize: 10 },
});
