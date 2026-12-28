# OrderFlow 0.2 (Phase 2)

A learning project: a small clothing shop with a catalogue, inventory and **fictitious** orders.
Java 21, Spring Boot 4.2, Maven, PostgreSQL 17, Apache Kafka 4.2. Everything runs locally:
no cloud, payments, secrets or paid APIs.

[Phase 1](https://github.com/nt-r-software/orderflow) is the starting point and is unchanged. Phase 2 keeps its UI,
HTTP API, database schema and event format, and restructures the code around the dependency rule.

## Run

Needs Docker with Compose. The first build downloads images and Maven dependencies.

```bash
docker compose up --build -d
```

```bash
./scripts/smoke.sh
```

Open <http://localhost:8080>. **Architecture & How it works** (<http://localhost:8080/architecture.html>) shows each
principle next to the real class and test, and lets you run failure scenarios against your own instance.

Stop and delete the demo data with:

```bash
docker compose down -v
```

Phase 2 uses its own Compose project (`orderflow-phase2`) but the same local ports as Phase 1: run one at a time.

To run the app from your own JDK 21 and Maven instead:

```bash
docker compose up -d postgres kafka
```

```bash
mvn spring-boot:run
```

## Test

Needs Docker (Testcontainers starts real PostgreSQL and Kafka).

```bash
mvn verify
```

| Kind | What it covers |
|---|---|
| Domain unit tests | Value objects, invariants, merging and limits, pinned fingerprint |
| Use case tests (no Spring) | Replay, key reuse, rollback, relay failure, duplicate events |
| Port contract tests | The same checks against the in-memory fake and PostgreSQL |
| Event contract test | Producer and consumer against one JSON file |
| Integration tests | HTTP API, oversell, same-key and opposite-order concurrency, two relays, broker failure, dead letters |
| Architecture tests | ArchUnit dependency rules, plus deliberately broken classes that they must reject |

## Architecture

```mermaid
flowchart LR
  subgraph IN[adapter.in]
    WEB[ShopController]
    LIS[OrderPlacedListener]
    TIM[OutboxSchedule]
  end
  subgraph APP[application]
    UC[PlaceOrder · ShopQueries<br/>RelayOutbox · FulfilOrder]
    PORTS{{ports}}
    DOM[domain]
  end
  subgraph OUT[adapter.out]
    DB[(PostgreSQL)]
    KP[KafkaEventPublisher]
  end
  WEB & LIS & TIM --> UC
  UC --> PORTS
  UC --> DOM
  PORTS --> DOM
  DB -. implements .-> PORTS
  KP -. implements .-> PORTS
```

Runtime flow: one transaction stores the order, reserves stock and writes the outbox; the relay publishes to Kafka;
the consumer writes a picking ticket once.

```mermaid
flowchart LR
  UI[Browser] -->|POST + Idempotency-Key| P[PlaceOrder]
  P --> TX[(order + stock + outbox)]
  TX --> R[RelayOutbox] --> K[[Kafka]] --> F[FulfilOrder] --> T[(picking ticket)]
```

Decisions, alternatives and trade-offs: [`docs/adr`](docs/adr).

## API

| Method and path | Purpose |
|---|---|
| `GET /api/products` | Catalogue with available stock |
| `POST /api/orders` | Place an order; requires an `Idempotency-Key` header (8–64 of `A-Z a-z 0-9 _ -`) |
| `GET /api/orders`, `GET /api/orders/{id}` | Latest 20 orders, or one order |
| `GET /api/pipeline` | Outbox and consumer counters |
| `GET /actuator/health` | Health |

`201` created · `200` replay (`Idempotent-Replay: true`) · `400` invalid · `404` unknown order ·
`409` not enough stock · `422` unknown product, or key reused with a different request.

```bash
curl -i http://localhost:8080/api/orders \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: example-0001' \
  -d '{"customerName":"Ada","lines":[{"sku":"CAP-CLAY-U","quantity":1}]}'
```

## CI

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) is manual (`workflow_dispatch`) only and has read-only
permissions: `mvn verify`, Compose validation and an image build. It never publishes or deploys anything.

## Screenshots

| Demo | Architecture & How it works |
|---|---|
| ![Demo](docs/screenshots/demo.png) | ![Architecture page](docs/screenshots/architecture.png) |

## Limits

No authentication, payments, order cancellation, stock expiry, dead-letter replay or data retention.
The database uses `trust` authentication and all ports are bound to `127.0.0.1`: local use only.
The application serves its own source and test files under `/source` for the architecture page.

## License

[MIT](LICENSE)
