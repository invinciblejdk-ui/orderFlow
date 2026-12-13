# Microservices Architecture & Java ↔ React Native Protocol

## 1. Service Topology (Eureka + API Gateway)

```text
                        ┌─────────────────────────────┐
                        │   React Native Mobile App   │
                        └──────────────┬──────────────┘
                                       │ REST (/api/**) & WS (/ws/stream)
                                       ▼
                        ┌─────────────────────────────┐
                        │    api-gateway (:8080)      │◄──── Discovers routes via
                        └──────────────┬──────────────┘      eureka-server (:8761)
           ┌────────────────┬──────────┴──────────┬─────────────────────┐
           ▼                ▼                     ▼                     ▼
┌──────────────────┐ ┌──────────────────┐ ┌──────────────────┐ ┌────────────────────────┐
│ market-feed-     │ │ orderflow-engine-│ │ alert-signal-    │ │ config-instrument-     │
│ service (:8085)  │ │ service (:8082)  │ │ service (:8083)  │ │ service (:8084)        │
│                  │ │                  │ │                  │ │                        │
│ • DhanHQ v2 WS   │ │ • 7 Instrument   │ │ • CALL/PUT BUY   │ │ • 7 Instruments Master │
│ • 20-Level Depth │ │   Contexts       │ │ • Velocity Blast │ │ • Whale (₹10 Cr) &     │
│ • Binary Decoder │ │ • Bookmap Core   │ │ • Reversal Log   │ │   Velocity (₹50 Cr)    │
│ • 24/7 Simulator │ │ • 6 Custom Eng.  │ │ • Alert History  │ │   Threshold Controls   │
└────────┬─────────┘ └────────▲─────────┘ └────────▲─────────┘ └────────────────────────┘
         │  Normalized Ticks  │                    │
         └────────────────────┴──► Event Stream ───┘
```

### Registered Services in Eureka (`http://localhost:8761`)
1. **`api-gateway`** (`:8080`) — Single mobile endpoint routing `/api/instruments/**`, `/api/config/**`, `/api/feed/**`, `/api/orderflow/**`, `/api/alerts/**`, and WebSocket `/ws/stream/**` via `lb://<service-id>`.
2. **`market-feed-service`** (`:8085`) — Connects to DhanHQ Standard (`wss://api-feed.dhan.co?version=2`) and 20-Level Depth (`wss://depth-api-feed.dhan.co/twentydepth`), or runs the built-in 24/7 simulator.
3. **`orderflow-engine-service`** (`:8082`) — Runs 7 isolated single-writer `InstrumentContext` pipelines (`NIFTY`, `BANKNIFTY`, `FINNIFTY`, `SENSEX`, `BANKEX`, `CRUDEOIL`, `NATURALGAS`), Bookmap core engines, and all 6 Custom Institutional Engines; exposes live mobile WebSocket `/ws/stream`.
4. **`alert-signal-service`** (`:8083`) — Stores and queries directional alerts (`CALL_BUY`, `PUT_BUY`), `VELOCITY_BLAST`, `REVERSAL`, `ICEBERG`, `ABSORPTION`, and `LIQUIDITY_SWEEP` events.
5. **`config-instrument-service`** (`:8084`) — Serves the 7-instrument registry and live threshold updates (Whale `₹10 Cr`, 3s Velocity `₹50 Cr`, Anti-whipsaw `8s`).

---

## 2. API Gateway Routes (Mobile → Gateway `:8080`)

| Gateway Path | Target Eureka Service | Purpose |
|---|---|---|
| `GET /api/instruments/**` | `config-instrument-service` | Fetch 7-instrument metadata & capabilities |
| `GET/PUT /api/config/**` | `config-instrument-service` | Read/update ₹10 Cr Whale, ₹50 Cr Velocity, cooldowns |
| `GET/POST /api/feed/**` | `market-feed-service` | Feed status, Live/Simulator mode switch, Dhan connect |
| `GET /api/orderflow/{symbol}/snapshot` | `orderflow-engine-service` | Full chart hydration on context switch |
| `WS /ws/stream` | `orderflow-engine-service` | Live 15 Hz `MARKET_FRAME` + instant `ALERT_EVENT` stream |
| `GET /api/alerts/**` | `alert-signal-service` | Historical alerts & filter by symbol/type |

---

## 3. Example WebSocket Frame (`GATEWAY -> MOBILE`)

```json
{
  "type": "MARKET_FRAME",
  "symbol": "NIFTY",
  "timestampMs": 1796662800125,
  "spotPrice": 24382.45,
  "leadLagDeltaSec": 1.4,
  "flow": {
    "totalNetCr": 18.42,
    "whaleFlowCr": 12.60,
    "callNetCr": 14.10,
    "putNetCr": -4.32,
    "velocity3sCr": 54.80
  },
  "levels": {
    "entry": 24385.0,
    "stopLoss": 24368.0,
    "target": 24420.0
  },
  "cvd": 42850,
  "dom": {
    "bids": [{ "price": 24382.0, "qty": 12450, "orders": 34, "isWall": true }],
    "asks": [{ "price": 24383.0, "qty": 4200, "orders": 18, "isWall": false }]
  }
}
```
