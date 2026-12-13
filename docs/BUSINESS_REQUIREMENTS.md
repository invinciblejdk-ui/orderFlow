# Business Requirements Document (BRD)

**Project:** Institutional Order Flow & Options Intelligence Platform  
**Architecture:** Java 21 Low-Latency Analytics Backend + React Native Mobile Terminal  
**Market Data Source:** DhanHQ WebSocket v2 (`api-feed` + `twentydepth`) & Built-in Market Replay Simulator  

---

## 1. Business Objective

Build a self-contained, institutional-grade order flow and options-premium trading platform inspired by Bookmap, tailored for Indian Index and Commodity derivatives. The Java backend performs all real-time market ingestion, order-book analytics, and custom institutional signal computation concurrently across 7 instruments, streaming low-latency snapshots and alerts to a dedicated React Native mobile trading client.

---

## 2. Supported Instruments & Isolation Rules (BR-01)

The platform MUST independently track and process all **7 instruments simultaneously** with zero cross-contamination of depth books, historical buffers, or alerts:

| # | Symbol | Exchange Segment (Dhan) | Underlying / Spot Segment | Max Depth Provided by Dhan |
|---|---|---|---|---|
| 1 | `NIFTY` | `NSE_FNO` | `IDX_I` (Nifty 50 Spot) | 20 Bid + 20 Ask (`twentydepth`) |
| 2 | `BANKNIFTY` | `NSE_FNO` | `IDX_I` (Nifty Bank Spot) | 20 Bid + 20 Ask (`twentydepth`) |
| 3 | `FINNIFTY` | `NSE_FNO` | `IDX_I` (Nifty Fin Service Spot) | 20 Bid + 20 Ask (`twentydepth`) |
| 4 | `SENSEX` | `BSE_FNO` | `IDX_I` (BSE Sensex Spot) | 5 Bid + 5 Ask (Full Packet; 20-level capable model) |
| 5 | `BANKEX` | `BSE_FNO` | `IDX_I` (BSE Bankex Spot) | 5 Bid + 5 Ask (Full Packet; 20-level capable model) |
| 6 | `CRUDEOIL` | `MCX_COMM` | Front-Month Futures | 5 Bid + 5 Ask (Full Packet; 20-level capable model) |
| 7 | `NATURALGAS` | `MCX_COMM` | Front-Month Futures | 5 Bid + 5 Ask (Full Packet; 20-level capable model) |

### Isolation Business Rules
- Each instrument owns a dedicated `InstrumentContext` with isolated single-writer event processing and independent ring buffers.
- Switching the active symbol in the mobile app MUST immediately render that symbol's live + historical state without re-subscribing or losing background history.

---

## 3. Core Bookmap-Style Functional Requirements (BR-02)

All order-flow analytics are built from scratch in Java:

1. **Real-Time 20-Level DOM (Depth of Market):** Displays up to 20 Bid and 20 Ask levels (price, quantity, order count, cumulative depth, and liquidity wall highlights).
2. **Historical Market Depth & Liquidity Heatmap:** Stores time-indexed depth snapshots in a rolling memory buffer and renders a `(Time × Price)` intensity grid so resting liquidity walls, spoofing pulls, and migrations are visible over time.
3. **Time & Sales (Tape) & Aggressive Trade Classification:** Computes executed trade prints from `LTQ` / `ΔVolume` and classifies aggressor side via Quote Rule:
   - `Trade Price >= Best Ask` → **Aggressive Buyer**
   - `Trade Price <= Best Bid` → **Aggressive Seller**
   - Mid-spread prints fall back to Tick Rule (`price > prevPrice` → Buy, `price < prevPrice` → Sell).
4. **Real-Time Volume Bubbles:** Groups consecutive aggressive prints within configurable millisecond buckets into scaled directional bubbles rendered on the price/time canvas.
5. **Cumulative Volume Delta (CVD):** Running cumulative sum of `(Aggressive Buy Volume − Aggressive Sell Volume)` per instrument session.
6. **Volume Profile:** Horizontal price-level histogram tracking total volume, buy/sell split, **POC (Point of Control)**, and **Value Area (VAH/VAL - 70%)**.
7. **Order Book Add / Modify / Cancel Inference:** Because DhanHQ streams aggregated L2 price-level snapshots (not L3 individual order IDs), the engine diffs consecutive snapshots `(t-1)` vs `(t)` minus executed trade volume at each price level to estimate liquidity **Added**, **Modified**, and **Cancelled/Pulled**.
8. **Microstructure Event Detectors:**
   - **Large Order Detection:** Trade value or resting level quantity exceeding configurable per-instrument thresholds.
   - **Iceberg Order Detection:** Repeated executions at a static price level where resting depth repeatedly refills rather than depleting.
   - **Absorption Detection:** High aggressive volume hitting a level while price fails to advance/break through the defending liquidity wall.
   - **Liquidity Zones & Stop Runs / Sweeps:** Thick resting liquidity clusters + rapid multi-level sweeps through thin book zones followed by sharp snapback.

---

## 4. Six Custom Institutional Engine Requirements (BR-03 to BR-08)

### BR-03: Feature 1 — Dual-Line Institutional Premium Flow (₹ Crores)
- **Unit:** All values plotted on a **₹ Crore** Y-axis around a **0.00 Cr baseline** (`1 Crore = ₹10,000,000`).
- **Premium Turnover Formula:** `TradePremiumCr = (OptionTradePrice × TradeQuantity) / 10_000_000.0`
- **Separate CE & PE Calculation:** Tracks aggressive buyer and seller flow independently for Calls (`CE`) and Puts (`PE`), combining into signed directional flow:
  - Bullish contribution: `+CE Aggressive Buy` and `+PE Aggressive Sell`
  - Bearish contribution: `−PE Aggressive Buy` and `−CE Aggressive Sell`
- **Two Output Lines:**
  - **White Line (Total Net Premium Flow):** Cumulative/rolling net directional premium flow across all option trades.
  - **Gold Line (Institutional Whale Flow):** Subset counting only single prints or bursts `>= ₹10 Crores` (default, configurable).

### BR-04: Feature 2 — Live Spot Index Visualizer (1–2s Lead-Lag)
- Overlays the underlying **Spot Index** (`IDX_I` or MCX front futures) as a **dotted line** synchronized with option premium flow.
- Evaluates rolling **1–2 second cross-divergence**: when Option Whale Flow surges cleanly while Spot has not yet broken out, raises an **Early Breakout / Early Reversal** lead-lag indicator.

### BR-05: Feature 3 — Multi-Symbol Intelligent Context Switcher
- Mobile UI provides single-tap switching across all 7 symbols.
- Backend preserves separate historical time-series (`heatmap`, `flow`, `spot`, `CVD`, `signals`, `alerts`) per symbol and pushes an instant state hydration snapshot on switch, followed by real-time incremental deltas.

### BR-06: Feature 4 — Automated Entry, Stop-Loss & Target Engine
- Scans the active 20-level DOM for **Institutional Bid/Ask Liquidity Walls** (`levelQty >= wallMultiplier × medianTop20Qty`).
- When a directional bias is confirmed:
  - **Dynamic Entry Line:** Anchored at trigger/pullback price.
  - **Smart Stop-Loss Line:** Placed just beyond the defending Bid/Ask liquidity wall (plus configurable tick buffer).
  - **Dynamic Target / Exit Line:** Placed ahead of the next opposing institutional liquidity wall (enforcing minimum configurable Risk:Reward, e.g. `1:1.5` or `1:2`).

### BR-07: Feature 5 — Institutional Directional Signal Engine
- Generates actionable **`CALL BUY`** or **`PUT BUY`** alerts only when **all 3 confirmation pillars** align:
  1. **Zero-Cross Confirmation:** Net Flow (White) and/or Whale Flow (Gold) crosses cleanly through `0.00 Cr`.
  2. **Sequential Crore Expansion:** At least `N` consecutive calculation intervals (default `3`) expand in the signal direction.
  3. **Spot Confirmation:** Spot Index breaks/holds dynamic Support/Resistance or micro-swing high/low.

### BR-08: Feature 6 — Institutional Velocity & Reversal Engine (3-Second Engine)
- Maintains a **strict 3-second sliding window** (`[t - 3000ms, t]`) over timestamped Whale Flow events.
- **Velocity Blast Threshold:** When `|ΔWhaleFlow_3s| >= ₹50 Crores` (default, configurable):
  - Positive surge → **`CALL BUY VELOCITY BLAST`**
  - Negative surge → **`PUT BUY VELOCITY BLAST`**
- **Range-Bound Reversal Detection:** Identifies exhaustion spikes near intraday range extremes where velocity flips sharply while price stalls at an absorption wall.
- **Anti-Whipsaw Guard:** Suppresses duplicate or noisy opposite alerts using:
  - Minimum cooldown period (default `8 seconds`),
  - Minimum net Crore hysteresis band around zero,
  - Minimum Spot tick movement confirmation.

---

## 5. Non-Functional & Mobile UX Requirements (BR-09)

- **Latency & Threading:** Binary decoding and per-symbol calculations run on non-blocking worker pools; mobile WebSocket frames are coalesced/throttled (e.g., 10–20 FPS UI frames + instant high-priority push for alerts) to preserve mobile battery and smooth scrolling.
- **Resilience:** Automatic WebSocket reconnect with exponential backoff on both Dhan feeds (backend) and backend→mobile socket.
- **24/7 Testability:** Built-in `RealisticMarketSimulator` replays realistic order-book depth, whale sweeps, and ₹50 Cr velocity blasts across all 7 symbols when live Dhan tokens are absent or markets are closed.
- **Mobile-First Ergonomics:** Portrait & landscape support, dark institutional palette (high-contrast White `#FFFFFF` and Gold `#F5B700` flow lines), pinch/pan chart gestures, and instant push/in-app alert banners.
