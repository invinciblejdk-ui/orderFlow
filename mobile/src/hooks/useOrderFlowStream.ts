import { useEffect, useRef } from 'react';
import { apiClient } from '../services/api/apiClient';
import { orderflowApi } from '../services/api/orderflowApi';
import { OrderFlowWsClient } from '../services/ws/orderflowWsClient';
import { useTradingStore } from '../store/useTradingStore';

/**
 * Bootstraps REST hydration (config, 7-instrument summary, alerts, per-symbol snapshot)
 * and maintains the persistent WebSocket stream via API Gateway (:8080).
 */
export function useOrderFlowStream() {
  const activeSymbol = useTradingStore((s) => s.activeSymbol);
  const gatewayHost = useTradingStore((s) => s.gatewayHost);
  const ingestFrame = useTradingStore((s) => s.ingestFrame);
  const ingestAlert = useTradingStore((s) => s.ingestAlert);
  const setConnected = useTradingStore((s) => s.setConnected);
  const hydrateSymbolSnapshot = useTradingStore((s) => s.hydrateSymbolSnapshot);
  const setSummaries = useTradingStore((s) => s.setSummaries);
  const setAlerts = useTradingStore((s) => s.setAlerts);
  const updateThresholds = useTradingStore((s) => s.updateThresholds);
  const setFeedMode = useTradingStore((s) => s.setFeedMode);

  const clientRef = useRef<OrderFlowWsClient | null>(null);

  useEffect(() => {
    apiClient.setBaseUrl(gatewayHost);
    const wsUrl = gatewayHost.replace(/^http/, 'ws').replace(/\/+$/, '') + '/ws/stream';

    const client = new OrderFlowWsClient({
      onFrame: ingestFrame,
      onAlert: ingestAlert,
      onConnectionChange: setConnected,
    });
    clientRef.current = client;
    client.connect(wsUrl);

    // Initial bootstrap calls to API Gateway
    orderflowApi
      .fetchConfig()
      .then((cfg) => {
        updateThresholds({
          whaleThresholdCr: cfg.whaleThresholdCr,
          velocityThresholdCr: cfg.velocityThresholdCr,
          antiWhipsawCooldownMs: cfg.antiWhipsawCooldownMs,
        });
        setFeedMode(cfg.mode);
      })
      .catch(() => {});

    orderflowApi.fetchAlerts().then(setAlerts).catch(() => {});

    // Periodic 7-instrument summary refresh for the Watchlist screen
    const refreshSummary = () => {
      orderflowApi.fetchSummary().then(setSummaries).catch(() => {});
    };
    refreshSummary();
    const summaryTimer = setInterval(refreshSummary, 1500);

    return () => {
      clearInterval(summaryTimer);
      client.disconnect();
      clientRef.current = null;
    };
  }, [gatewayHost, ingestFrame, ingestAlert, setConnected, setSummaries, setAlerts, updateThresholds, setFeedMode]);

  useEffect(() => {
    clientRef.current?.subscribeSymbol(activeSymbol);
    orderflowApi
      .fetchSnapshot(activeSymbol)
      .then((snap) =>
        hydrateSymbolSnapshot(
          snap.symbol,
          snap.latestFrame,
          snap.flowHistory ?? [],
          snap.recentAlerts ?? []
        )
      )
      .catch(() => {});
  }, [activeSymbol, hydrateSymbolSnapshot]);
}
