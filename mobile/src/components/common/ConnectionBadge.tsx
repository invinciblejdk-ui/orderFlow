import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { AppIcon } from './AppIcon';
import { THEME } from '../../constants/theme';

interface ConnectionBadgeProps {
  connected: boolean;
  mode: 'LIVE' | 'SIMULATOR';
}

export const ConnectionBadge: React.FC<ConnectionBadgeProps> = ({ connected, mode }) => {
  const statusColor = connected ? THEME.bullish : THEME.bearish;
  return (
    <View style={[styles.badge, { borderColor: statusColor }]}>
      <AppIcon name={connected ? 'connected' : 'disconnected'} size={14} color={statusColor} />
      <Text style={[styles.label, { color: statusColor }]}>
        {connected ? mode : 'OFFLINE'}
      </Text>
    </View>
  );
};

const styles = StyleSheet.create({
  badge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 999,
    borderWidth: 1,
    backgroundColor: THEME.bgCard,
  },
  label: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 0.4,
  },
});
