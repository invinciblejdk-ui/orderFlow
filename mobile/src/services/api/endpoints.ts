import { InstrumentSymbol } from '../../types/orderflow';

/**
 * All routes target the Spring Cloud API Gateway (:8080),
 * which resolves downstream Eureka services via lb://<service-id>.
 */
export const API_ENDPOINTS = {
  instruments: '/api/instruments',
  config: '/api/config',
  feedStatus: '/api/feed/status',
  feedMode: '/api/feed/mode',
  feedCredentials: '/api/feed/dhan/credentials',
  orderflowSummary: '/api/orderflow/summary',
  orderflowSnapshot: (symbol: InstrumentSymbol) => `/api/orderflow/${symbol}/snapshot`,
  alerts: (symbol?: InstrumentSymbol) =>
    symbol ? `/api/alerts?symbol=${symbol}` : '/api/alerts',
} as const;
