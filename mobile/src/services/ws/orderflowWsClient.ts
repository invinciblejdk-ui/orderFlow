import { ENV } from '../../config/env';
import { AlertEvent, InstrumentSymbol, MarketFrame } from '../../types/orderflow';

type IncomingSocketMessage = MarketFrame | AlertEvent;

interface WsCallbacks {
  onFrame: (frame: MarketFrame) => void;
  onAlert: (alert: AlertEvent) => void;
  onConnectionChange: (connected: boolean) => void;
}

/**
 * Auto-reconnecting WebSocket client targeting the Spring Cloud API Gateway (/ws/stream).
 */
export class OrderFlowWsClient {
  private ws: WebSocket | null = null;
  private url: string = ENV.WS_URL;
  private activeSymbol: InstrumentSymbol = 'NIFTY';
  private callbacks: WsCallbacks;
  private reconnectAttempt = 0;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private manuallyClosed = false;

  constructor(callbacks: WsCallbacks) {
    this.callbacks = callbacks;
  }

  connect(url = this.url) {
    this.url = url;
    this.manuallyClosed = false;
    this.openSocket();
  }

  subscribeSymbol(symbol: InstrumentSymbol) {
    this.activeSymbol = symbol;
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(JSON.stringify({ type: 'SUBSCRIBE', symbol }));
    }
  }

  disconnect() {
    this.manuallyClosed = true;
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    this.ws?.close();
    this.ws = null;
    this.callbacks.onConnectionChange(false);
  }

  private openSocket() {
    try {
      this.ws = new WebSocket(this.url);

      this.ws.onopen = () => {
        this.reconnectAttempt = 0;
        this.callbacks.onConnectionChange(true);
        this.subscribeSymbol(this.activeSymbol);
      };

      this.ws.onmessage = (event) => {
        try {
          const payload = JSON.parse(event.data) as IncomingSocketMessage;
          if (payload.type === 'MARKET_FRAME') {
            this.callbacks.onFrame(payload);
          } else if (payload.type === 'ALERT_EVENT') {
            this.callbacks.onAlert(payload);
          }
        } catch {
          // Ignore malformed frames cleanly without dropping socket
        }
      };

      this.ws.onerror = () => {
        this.callbacks.onConnectionChange(false);
      };

      this.ws.onclose = () => {
        this.callbacks.onConnectionChange(false);
        if (!this.manuallyClosed) {
          this.scheduleReconnect();
        }
      };
    } catch {
      this.callbacks.onConnectionChange(false);
      if (!this.manuallyClosed) {
        this.scheduleReconnect();
      }
    }
  }

  private scheduleReconnect() {
    const delay = Math.min(
      ENV.WS_RECONNECT_BASE_MS * Math.pow(2, this.reconnectAttempt),
      ENV.WS_RECONNECT_MAX_MS
    );
    this.reconnectAttempt += 1;
    this.reconnectTimer = setTimeout(() => this.openSocket(), delay);
  }
}
