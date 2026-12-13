# Institutional Order Flow Trading Platform (Spring Cloud + React Native)

Bookmap-inspired order flow analytics platform + 6 custom institutional ₹ Crore options/spot engines, structured as a **Spring Boot / Spring Cloud Microservices** backend (with **Eureka Discovery Server** and **API Gateway**) and a **React Native (TypeScript)** mobile trading terminal.

## Folder Structure

```text
projectNew/
├── config/                                 # Shared instrument definitions & defaults
├── docs/                                   # Business Requirements & Microservices Protocol
├── backend/                                # Java 21 Spring Cloud Maven Multi-Module Reactor
│   ├── pom.xml                             # Parent BOM (Spring Boot 3.4 + Spring Cloud 2024.0)
│   ├── common-contracts/                   # Shared DTOs, InstrumentKey enum, & event contracts
│   ├── eureka-server/                      # Port 8761 — Service Discovery Registry
│   ├── api-gateway/                        # Port 8080 — Single REST + WebSocket Entry for Mobile
│   ├── market-feed-service/                # Port 8085 — DhanHQ v2 WS + 24/7 Simulator (Eureka client)
│   ├── orderflow-engine-service/           # Port 8082 — 7 Isolated Bookmap + 6 Custom Engines (Eureka client)
│   ├── alert-signal-service/               # Port 8083 — Signal History, Velocity Blast & Alerts (Eureka client)
│   └── config-instrument-service/          # Port 8084 — 7 Instruments & Dynamic Thresholds (Eureka client)
└── mobile/                                 # React Native (TypeScript) Mobile Trading Client
    └── src/
        ├── types/                          # TypeScript contracts matching backend frames
        ├── constants/                      # 7 instruments metadata & dark institutional theme
        ├── services/                       # WS & REST clients pointing to API Gateway (:8080)
        ├── store/                          # Instant 7-symbol context-switching state store
        ├── components/                     # Heatmap/Bubble canvas, Dual-Line Flow, 20-Level DOM, Alerts
        ├── screens/                        # Chart, Institutional Flow, DOM/Profile, Tape/Alerts, Settings
        └── navigation/                     # Mobile navigation
```

## Documentation

- [Business Requirements Document](docs/BUSINESS_REQUIREMENTS.md)
- [Microservices Architecture & Protocol](docs/ARCHITECTURE_AND_PROTOCOL.md)

