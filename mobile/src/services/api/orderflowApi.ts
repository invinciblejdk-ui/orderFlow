import {
  AlertEvent,
  FlowHistoryPoint,
  InstrumentSummaryDto,
  InstrumentSymbol,
  MarketFrame,
} from '../../types/orderflow';
import { apiClient } from './apiClient';
import { API_ENDPOINTS } from './endpoints';

export interface EngineConfigPayload {
  whaleThresholdCr: number;
  velocityThresholdCr: number;
  velocityWindowMs: number;
  leadLagWindowMs: number;
  antiWhipsawCooldownMs: number;
  sequentialExpansionTicks: number;
  liquidityWallMultiplier: number;
  mode: 'LIVE' | 'SIMULATOR';
}

export interface SymbolSnapshotResponse {
  symbol: InstrumentSymbol;
  latestFrame: MarketFrame | null;
  flowHistory: FlowHistoryPoint[];
  recentAlerts: AlertEvent[];
}

export const orderflowApi = {
  fetchSummary() {
    return apiClient.request<InstrumentSummaryDto[]>(API_ENDPOINTS.orderflowSummary);
  },
  fetchSnapshot(symbol: InstrumentSymbol) {
    return apiClient.request<SymbolSnapshotResponse>(API_ENDPOINTS.orderflowSnapshot(symbol));
  },
  fetchAlerts(symbol?: InstrumentSymbol) {
    return apiClient.request<AlertEvent[]>(API_ENDPOINTS.alerts(symbol));
  },
  fetchConfig() {
    return apiClient.request<EngineConfigPayload>(API_ENDPOINTS.config);
  },
  updateConfig(payload: Partial<EngineConfigPayload>) {
    return apiClient.request<EngineConfigPayload>(API_ENDPOINTS.config, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
  switchFeedMode(mode: 'LIVE' | 'SIMULATOR') {
    return apiClient.request<{ mode: 'LIVE' | 'SIMULATOR' }>(API_ENDPOINTS.feedMode, {
      method: 'POST',
      body: JSON.stringify({ mode }),
    });
  },
  saveDhanCredentials(clientId: string, accessToken: string) {
    return apiClient.request<Record<string, unknown>>(API_ENDPOINTS.feedCredentials, {
      method: 'POST',
      body: JSON.stringify({ clientId, accessToken }),
    });
  },
};
