import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { THEME } from '../../constants/theme';
import { useTradingStore } from '../../store/useTradingStore';
import { AppIcon } from '../common/AppIcon';

export const VelocityBlastBanner: React.FC = () => {
  const activeSymbol = useTradingStore((s) => s.activeSymbol);
  const latestAlert = useTradingStore((s) =>
    s.alerts.find((a) => a.symbol === activeSymbol)
  );

  if (!latestAlert) {
    return null;
  }

  const isBull =
    latestAlert.alertType === 'CALL_BUY' ||
    latestAlert.alertType === 'VELOCITY_BLAST_CALL';
  const accent = isBull ? THEME.bullish : THEME.goldWhaleLine;

  return (
    <View style={[styles.banner, { borderColor: accent }]}>
      <AppIcon
        name={
          latestAlert.alertType.includes('VELOCITY')
            ? 'velocityBlast'
            : isBull
            ? 'bullArrow'
            : 'bearArrow'
        }
        size={16}
        color={accent}
      />
      <Text style={[styles.text, { color: accent }]} numberOfLines={1}>
        {latestAlert.alertType}: {latestAlert.message}
      </Text>
    </View>
  );
};

const styles = StyleSheet.create({
  banner: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    marginHorizontal: 12,
    marginTop: 6,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: THEME.bgCard,
    borderWidth: 1,
  },
  text: { flex: 1, fontSize: 12, fontWeight: '700' },
});
