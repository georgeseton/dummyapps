# Java OTel Demo Apps — Observe by Snowflake

Three Spring Boot services wired together with distributed tracing, metrics, and logs via the OpenTelemetry Java Agent. All telemetry is shipped to **Observe by Snowflake** over OTLP/HTTP.

```
abc1_order-service-demo (8080)
        │  GET /inventory/{productId}
        ▼
abc1_inventory-service-demo (8081)
        │  POST /notifications  (on low stock)
        ▼
abc1_notification-service-demo (8082)
```

---

## Service names (as they appear in Observe)

| Service | Port | `service.name` |
|---|---|---|
| Order Service | 8080 | `abc1_order-service-demo` |
| Inventory Service | 8081 | `abc1_inventory-service-demo` |
| Notification Service | 8082 | `abc1_notification-service-demo` |

---

## Prerequisites

- **Java 17+** — `java -version`
- **Maven 3.8+** — `mvn -version`
- An **Observe by Snowflake** workspace with an OTLP ingest token

---

## Quick start

### 1. Configure credentials

```bash
cp .env.example .env
# Edit .env and fill in OBSERVE_ENDPOINT and OBSERVE_TOKEN
```

Your `.env` should look like:
```
OBSERVE_ENDPOINT=https://123456789012.collect.observeinc.com
OBSERVE_TOKEN=your-datastream-token-here
```

### 2. Download the OTel Java Agent

```bash
./scripts/download-agent.sh
```

This downloads `opentelemetry-javaagent.jar` (~20 MB) into the project root.

### 3. Start all three services

```bash
./scripts/start-all.sh
```

This builds the JARs, then starts all three services in the background. Logs go to `logs/`.

### 4. Generate some traffic (optional)

```bash
./scripts/generate-traffic.sh
```

Sends a request every 10 seconds through the full Order → Inventory → Notification chain.

### 5. Stop everything

```bash
./scripts/stop-all.sh
```

---

## Manual curl examples

```bash
# Create an order (triggers distributed trace: Order → Inventory → Notification if low stock)
curl -X POST http://localhost:8080/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId":"CUST-A","productId":"PROD-003","quantity":2}'

# List orders
curl http://localhost:8080/orders

# Check inventory directly
curl http://localhost:8081/inventory/PROD-003

# View notifications
curl http://localhost:8082/notifications
```

---

## What you'll see in Observe

### Traces
- **Distributed traces** spanning all three services on every order creation
- `order.create` → `inventory.check-stock` → `notification.receive` → `notification.deliver`
- Scheduled batch spans: `order.process-batch`, `inventory.replenish-batch`, `notification.health-check`

### Metrics
| Metric | Service | Description |
|---|---|---|
| `orders.created` | abc1_order-service-demo | Orders successfully confirmed |
| `orders.failed` | abc1_order-service-demo | Orders rejected (insufficient stock) |
| `inventory.stock_checks` | abc1_inventory-service-demo | Stock check calls |
| `inventory.low_stock_alerts` | abc1_inventory-service-demo | Low-stock alerts fired |
| `inventory.total_stock` | abc1_inventory-service-demo | Total units (gauge) |
| `notifications.received` | abc1_notification-service-demo | Notifications received |
| `notifications.delivered` | abc1_notification-service-demo | Notifications delivered |
| `jvm.*` | all | JVM heap, GC, threads, classes (auto by agent) |
| `process.runtime.*` | all | CPU, uptime (auto by agent) |

### Logs
Structured logs with `trace_id` and `span_id` fields injected automatically by the OTel agent — correlates directly with trace data in Observe.

---

## Observe configuration notes

- **OTLP protocol**: `http/protobuf` (the default for Observe's ingest endpoint)
- **Auth header**: `Authorization: Bearer <token>` — set via `OBSERVE_TOKEN`
- **Endpoint path**: The agent appends `/v1/traces`, `/v1/metrics`, `/v1/logs` automatically
- If your workspace requires a specific dataset token per signal type, set:
  ```
  OTEL_EXPORTER_OTLP_TRACES_HEADERS=Authorization=Bearer <traces-token>
  OTEL_EXPORTER_OTLP_METRICS_HEADERS=Authorization=Bearer <metrics-token>
  OTEL_EXPORTER_OTLP_LOGS_HEADERS=Authorization=Bearer <logs-token>
  ```
  and remove the single `OTEL_EXPORTER_OTLP_HEADERS` line from `start-all.sh`.

---

## Project layout

```
java-otel-apps/
├── pom.xml                        # Parent Maven POM
├── .env.example                   # Credentials template
├── scripts/
│   ├── download-agent.sh          # Fetches opentelemetry-javaagent.jar
│   ├── start-all.sh               # Builds + starts all 3 services
│   ├── stop-all.sh                # Stops all 3 services
│   └── generate-traffic.sh        # Light traffic generator
├── order-service/                 # Port 8080
├── inventory-service/             # Port 8081
└── notification-service/          # Port 8082
```
