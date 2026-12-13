import React from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity } from 'react-native';
import { INSTRUMENTS } from '../../constants/instruments';
import { THEME } from '../../constants/theme';
import { useTradingStore } from '../../store/useTradingStore';

export const InstrumentSwitcherBar: React.FC = () => {
  const activeSymbol = useTradingStore((s) => s.activeSymbol);
  const setActiveSymbol = useTradingStore((s) => s.setActiveSymbol);

  return (
    <ScrollView
      horizontal
      showsHorizontalScrollIndicator={false}
      contentContainerStyle={styles.container}
    >
      {INSTRUMENTS.map((inst) => {
        const active = inst.symbol === activeSymbol;
        return (
          <TouchableOpacity
            key={inst.symbol}
            onPress={() => setActiveSymbol(inst.symbol)}
            style={[styles.pill, active && styles.pillActive]}
          >
            <Text style={[styles.label, active && styles.labelActive]}>
              {inst.label}
            </Text>
            <Text style={styles.depthTag}>{inst.maxDepthLevels}L</Text>
          </TouchableOpacity>
        );
      })}
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    gap: 8,
    backgroundColor: THEME.bgPrimary,
  },
  pill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderRadius: 8,
    backgroundColor: THEME.bgCard,
    borderWidth: 1,
    borderColor: THEME.border,
  },
  pillActive: {
    borderColor: THEME.goldWhaleLine,
    backgroundColor: '#1E2538',
  },
  label: {
    color: THEME.textMuted,
    fontSize: 12,
    fontWeight: '700',
  },
  labelActive: {
    color: THEME.textPrimary,
  },
  depthTag: {
    color: THEME.spotDottedLine,
    fontSize: 10,
    fontWeight: '600',
  },
});
