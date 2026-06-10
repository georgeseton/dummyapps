#!/usr/bin/env bash
set -euo pipefail

# ─── Load .env if present ────────────────────────────────────────────────────
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="${SCRIPT_DIR}/.."

if [ -f "${ROOT_DIR}/.env" ]; then
    # shellcheck disable=SC1091
    set -a; source "${ROOT_DIR}/.env"; set +a
    echo "Loaded configuration from .env"
fi

# ─── Validate required vars ──────────────────────────────────────────────────
if [ -z "${OBSERVE_ENDPOINT:-}" ] || [ -z "${OBSERVE_TOKEN:-}" ]; then
    echo "ERROR: OBSERVE_ENDPOINT and OBSERVE_TOKEN must be set."
    echo "  Copy .env.example to .env and fill in your Observe credentials."
    exit 1
fi

# ─── Ensure agent exists ─────────────────────────────────────────────────────
AGENT_JAR="${ROOT_DIR}/opentelemetry-javaagent.jar"
if [ ! -f "$AGENT_JAR" ]; then
    echo "OTel agent not found — downloading..."
    bash "${SCRIPT_DIR}/download-agent.sh"
fi

# ─── Ensure JARs are built ───────────────────────────────────────────────────
echo "Building all services..."
cd "$ROOT_DIR"
mvn -q clean package -DskipTests

# ─── Common OTel JVM flags ───────────────────────────────────────────────────
# W3C TraceContext + Baggage propagation (required by Observe)
OTEL_COMMON=(
    "-javaagent:${AGENT_JAR}"
    "-Dotel.propagators=tracecontext,baggage"
    "-Dotel.exporter.otlp.endpoint=${OBSERVE_ENDPOINT}"
    "-Dotel.exporter.otlp.headers=Authorization=Bearer ${OBSERVE_TOKEN}"
    "-Dotel.exporter.otlp.protocol=http/protobuf"
    "-Dotel.metrics.exporter=otlp"
    "-Dotel.logs.exporter=otlp"
    "-Dotel.traces.exporter=otlp"
    # Emit JVM runtime metrics
    "-Dotel.instrumentation.runtime-telemetry.enabled=true"
    "-Dotel.instrumentation.runtime-telemetry-java17.enabled=true"
    # Batch log export
    "-Dotel.blrp.schedule.delay=5000"
)

LOGS_DIR="${ROOT_DIR}/logs"
mkdir -p "$LOGS_DIR"

# ─── Start Notification Service (no downstream deps) ─────────────────────────
echo "Starting abc1_notification-service-demo on :8082..."
java "${OTEL_COMMON[@]}" \
    -Dotel.service.name=abc1_notification-service-demo \
    -jar "${ROOT_DIR}/notification-service/target/notification-service-1.0.0.jar" \
    > "${LOGS_DIR}/notification-service.log" 2>&1 &
NOTIF_PID=$!
echo "  PID: ${NOTIF_PID}"

sleep 3

# ─── Start Inventory Service ─────────────────────────────────────────────────
echo "Starting abc1_inventory-service-demo on :8081..."
java "${OTEL_COMMON[@]}" \
    -Dotel.service.name=abc1_inventory-service-demo \
    -DNOTIFICATION_SERVICE_URL="${NOTIFICATION_SERVICE_URL:-http://localhost:8082}" \
    -jar "${ROOT_DIR}/inventory-service/target/inventory-service-1.0.0.jar" \
    > "${LOGS_DIR}/inventory-service.log" 2>&1 &
INV_PID=$!
echo "  PID: ${INV_PID}"

sleep 3

# ─── Start Order Service ──────────────────────────────────────────────────────
echo "Starting abc1_order-service-demo on :8080..."
java "${OTEL_COMMON[@]}" \
    -Dotel.service.name=abc1_order-service-demo \
    -DINVENTORY_SERVICE_URL="${INVENTORY_SERVICE_URL:-http://localhost:8081}" \
    -jar "${ROOT_DIR}/order-service/target/order-service-1.0.0.jar" \
    > "${LOGS_DIR}/order-service.log" 2>&1 &
ORDER_PID=$!
echo "  PID: ${ORDER_PID}"

# ─── Save PIDs ────────────────────────────────────────────────────────────────
mkdir -p "${ROOT_DIR}/.pids"
echo "${ORDER_PID}" > "${ROOT_DIR}/.pids/order-service.pid"
echo "${INV_PID}"   > "${ROOT_DIR}/.pids/inventory-service.pid"
echo "${NOTIF_PID}" > "${ROOT_DIR}/.pids/notification-service.pid"
printf '%s\n' "$ORDER_PID" "$INV_PID" "$NOTIF_PID" > "${ROOT_DIR}/.pids/all.pids"

echo ""
echo "All services started. Logs in: ${LOGS_DIR}/"
echo ""
echo "  Order Service:        http://localhost:8080/orders"
echo "  Inventory Service:    http://localhost:8081/inventory"
echo "  Notification Service: http://localhost:8082/notifications"
echo ""
echo "Run ./scripts/stop-all.sh to stop."
