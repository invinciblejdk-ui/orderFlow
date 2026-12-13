import React, { useState } from 'react';
import { ScrollView, StyleSheet, Switch, Text, TextInput, TouchableOpacity, View } from 'react-native';
import { GATEWAY_PRESETS } from '../config/env';
import { THEME } from '../constants/theme';
import { apiClient } from '../services/api/apiClient';
import { orderflowApi } from '../services/api/orderflowApi';
import { useTradingStore } from '../store/useTradingStore';

export const SettingsScreen: React.FC = () => {
  const gatewayHost = useTradingStore((s) => s.gatewayHost);
  const setGatewayHost = useTradingStore((s) => s.setGatewayHost);
  const feedMode = useTradingStore((s) => s.feedMode);
  const setFeedMode = useTradingStore((s) => s.setFeedMode);
  const whaleThresholdCr = useTradingStore((s) => s.whaleThresholdCr);
  const velocityThresholdCr = useTradingStore((s) => s.velocityThresholdCr);
  const antiWhipsawCooldownMs = useTradingStore((s) => s.antiWhipsawCooldownMs);
  const updateThresholds = useTradingStore((s) => s.updateThresholds);

  const [dhanClientId, setDhanClientId] = useState('');
  const [dhanToken, setDhanToken] = useState('');
  const [statusMsg, setStatusMsg] = useState('');

  const handleSaveBackend = async () => {
    try {
      apiClient.setBaseUrl(gatewayHost);
      await orderflowApi.updateConfig({
        whaleThresholdCr,
        velocityThresholdCr,
        antiWhipsawCooldownMs,
        mode: feedMode,
      });
      await orderflowApi.switchFeedMode(feedMode);
      if (dhanClientId.trim() && dhanToken.trim()) {
        await orderflowApi.saveDhanCredentials(dhanClientId.trim(), dhanToken.trim());
      }
      setStatusMsg('Synced configuration with API Gateway.');
    } catch (err: any) {
      setStatusMsg(`Sync failed: ${err?.message ?? 'Check Gateway URL'}`);
    }
  };

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <View style={styles.card}>
        <Text style={styles.label}>API Gateway URL (Wi-Fi / Virtual Device)</Text>
        <TextInput
          style={styles.input}
          value={gatewayHost}
          onChangeText={setGatewayHost}
          autoCapitalize="none"
        />
        <View style={styles.presetRow}>
          <TouchableOpacity
            style={styles.presetBtn}
            onPress={() => setGatewayHost(GATEWAY_PRESETS.WIFI_LAN)}
          >
            <Text style={styles.presetText}>Wi-Fi LAN</Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={styles.presetBtn}
            onPress={() => setGatewayHost(GATEWAY_PRESETS.ANDROID_EMULATOR)}
          >
            <Text style={styles.presetText}>Android Virtual</Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={styles.presetBtn}
            onPress={() => setGatewayHost(GATEWAY_PRESETS.IOS_SIMULATOR)}
          >
            <Text style={styles.presetText}>iOS Sim</Text>
          </TouchableOpacity>
        </View>

        <View style={styles.switchRow}>
          <Text style={styles.label}>Live DhanHQ Feed (vs 24/7 Simulator)</Text>
          <Switch
            value={feedMode === 'LIVE'}
            onValueChange={(val) => setFeedMode(val ? 'LIVE' : 'SIMULATOR')}
          />
        </View>

        <Text style={styles.label}>Dhan Client ID</Text>
        <TextInput
          style={styles.input}
          value={dhanClientId}
          onChangeText={setDhanClientId}
          placeholder="Optional for LIVE mode"
          placeholderTextColor={THEME.textMuted}
        />

        <Text style={styles.label}>Dhan Access Token</Text>
        <TextInput
          style={styles.input}
          value={dhanToken}
          onChangeText={setDhanToken}
          secureTextEntry
          placeholder="Optional for LIVE mode"
          placeholderTextColor={THEME.textMuted}
        />

        <Text style={styles.label}>Whale Threshold (₹ Crores)</Text>
        <TextInput
          style={styles.input}
          keyboardType="numeric"
          value={String(whaleThresholdCr)}
          onChangeText={(v) => updateThresholds({ whaleThresholdCr: Number(v) || 10 })}
        />

        <Text style={styles.label}>3s Velocity Blast Threshold (₹ Crores)</Text>
        <TextInput
          style={styles.input}
          keyboardType="numeric"
          value={String(velocityThresholdCr)}
          onChangeText={(v) => updateThresholds({ velocityThresholdCr: Number(v) || 50 })}
        />

        <Text style={styles.label}>Anti-Whipsaw Cooldown (ms)</Text>
        <TextInput
          style={styles.input}
          keyboardType="numeric"
          value={String(antiWhipsawCooldownMs)}
          onChangeText={(v) => updateThresholds({ antiWhipsawCooldownMs: Number(v) || 8000 })}
        />

        <TouchableOpacity style={styles.saveBtn} onPress={handleSaveBackend}>
          <Text style={styles.saveBtnText}>Apply & Sync with Backend</Text>
        </TouchableOpacity>

        {!!statusMsg && <Text style={styles.status}>{statusMsg}</Text>}
      </View>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: THEME.bgPrimary },
  content: { padding: 12 },
  card: {
    backgroundColor: THEME.bgCard,
    borderRadius: 12,
    padding: 16,
    borderWidth: 1,
    borderColor: THEME.border,
    gap: 10,
  },
  label: { color: THEME.textMuted, fontSize: 12, fontWeight: '600' },
  input: {
    backgroundColor: THEME.bgPrimary,
    color: THEME.textPrimary,
    borderWidth: 1,
    borderColor: THEME.border,
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
  },
  switchRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 6,
  },
  saveBtn: {
    marginTop: 6,
    backgroundColor: THEME.goldWhaleLine,
    borderRadius: 8,
    paddingVertical: 12,
    alignItems: 'center',
  },
  saveBtnText: { color: '#0A0E17', fontWeight: '800', fontSize: 13 },
  status: { color: THEME.spotDottedLine, fontSize: 12, textAlign: 'center', marginTop: 4 },
  presetRow: { flexDirection: 'row', gap: 6 },
  presetBtn: {
    flex: 1,
    paddingVertical: 6,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: THEME.border,
    backgroundColor: THEME.bgPrimary,
    alignItems: 'center',
  },
  presetText: { color: THEME.spotDottedLine, fontSize: 11, fontWeight: '700' },
});
