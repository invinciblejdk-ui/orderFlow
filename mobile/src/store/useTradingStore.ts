import { create } from 'zustand';
import { ENV } from '../config/env';
import {
  AlertEvent,
  FlowHistoryPoint,
  InstrumentSummaryDto,
  InstrumentSymbol,
  MarketFrame,
} from '../types/orderflow';

interface TradingState {
  activeSymbol: InstrumentSymbol;
  connected: boolean;
  feedMode: 'LIVE' | 'SIMULATOR';
  gatewayHost: string;
  whaleThresholdCr: number;
  velocityThresholdCr: number;
  antiWhipsawCooldownMs: number;

  // Isolated per-instrument state so switching charts never mixes data
  framesBySymbol: Partial<Record<InstrumentSymbol, MarketFrame>>;
  flowHistoryBySymbol: Partial<Record<InstrumentSymbol, FlowHistoryPoint[]>>;
  summariesBySymbol: Partial<Record<InstrumentSymbol, InstrumentSummaryDto>>;
  alerts: AlertEvent[];

  setActiveSymbol: (symbol: InstrumentSymbol) => void;
  setConnected: (connected: boolean) => void;
  setFeedMode: (mode: 'LIVE' | 'SIMULATOR') => void;
  setGatewayHost: (host: string) => void;
  updateThresholds: (params: {
    whaleThresholdCr?: number;
    velocityThresholdCr?: number;
    antiWhipsawCooldownMs?: number;
  }) => void;
  hydrateSymbolSnapshot: (
    symbol: InstrumentSymbol,
    latestFrame: MarketFrame | null,
    flowHistory: FlowHistoryPoint[],
    recentAlerts: AlertEvent[]
  ) => void;
  setSummaries: (items: InstrumentSummaryDto[]) => void;
  setAlerts: (items: AlertEvent[]) => void;
  ingestFrame: (frame: MarketFrame) => void;
  ingestAlert: (alert: AlertEvent) => void;
}

export const useTradingStore = create<TradingState>((set) => ({
  activeSymbol: 'NIFTY',
  connected: false,
  feedMode: 'SIMULATOR',
  gatewayHost: ENV.API_BASE_URL,
  whaleThresholdCr: 10,
  velocityThresholdCr: 50,
  antiWhipsawCooldownMs: 8000,
  framesBySymbol: {},
  flowHistoryBySymbol: {},
  summariesBySymbol: {},
  alerts: [],

  setActiveSymbol: (activeSymbol) => set({ activeSymbol }),
  setConnected: (connected) => set({ connected }),
  setFeedMode: (feedMode) => set({ feedMode }),
  setGatewayHost: (gatewayHost) => set({ gatewayHost }),
  updateThresholds: (params) => set((state) => ({ ...state, ...params })),

  hydrateSymbolSnapshot: (symbol, latestFrame, flowHistory, recentAlerts) =>
    set((state) => ({
      framesBySymbol: latestFrame
        ? { ...state.framesBySymbol, [symbol]: latestFrame }
        : state.framesBySymbol,
      flowHistoryBySymbol: {
        ...state.flowHistoryBySymbol,
        [symbol]: flowHistory.slice(-300),
      },
      alerts: state.alerts.length > 0 ? state.alerts : recentAlerts,
    })),

  setSummaries: (items) =>
    set(() => {
      const map: Partial<Record<InstrumentSymbol, InstrumentSummaryDto>> = {};
      for (const item of items) {
        map[item.symbol] = item;
      }
      return { summariesBySymbol: map };
    }),

  setAlerts: (items) => set({ alerts: items.slice(0, 150) }),

  ingestFrame: (frame) =>
    set((state) => {
      const existingHistory = state.flowHistoryBySymbol[frame.symbol] ?? [];
      const nextHistory: FlowHistoryPoint[] = [
        ...existingHistory,
        {
          timestampMs: frame.timestampMs,
          totalNetCr: frame.flow.totalNetCr,
          whaleFlowCr: frame.flow.whaleFlowCr,
          spotPrice: frame.spotPrice,
        },
      ].slice(-300);

      return {
        framesBySymbol: {
          ...state.framesBySymbol,
          [frame.symbol]: frame,
        },
        flowHistoryBySymbol: {
          ...state.flowHistoryBySymbol,
          [frame.symbol]: nextHistory,
        },
      };
    }),

  ingestAlert: (alert) =>
    set((state) => ({
      alerts: [alert, ...state.alerts.filter((a) => a.id !== alert.id)].slice(0, 150),
    })),
}));
