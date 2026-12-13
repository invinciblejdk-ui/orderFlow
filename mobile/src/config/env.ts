import { Platform } from 'react-native';

export const GATEWAY_PRESETS = {
  WIFI_LAN: 'http://192.168.1.14:8080',
  ANDROID_EMULATOR: 'http://10.0.2.2:8080',
  IOS_SIMULATOR: 'http://localhost:8080',
} as const;

const DEFAULT_API_URL =
  Platform.OS === 'android'
    ? GATEWAY_PRESETS.WIFI_LAN
    : GATEWAY_PRESETS.IOS_SIMULATOR;

export const ENV = {
  API_BASE_URL: DEFAULT_API_URL,
  WS_URL: DEFAULT_API_URL.replace(/^http/, 'ws') + '/ws/stream',
  REQUEST_TIMEOUT_MS: 8000,
  WS_RECONNECT_BASE_MS: 1000,
  WS_RECONNECT_MAX_MS: 15000,
} as const;
