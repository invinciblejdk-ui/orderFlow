#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND_DIR="$ROOT_DIR/backend"
LOG_DIR="$ROOT_DIR/logs"
PID_FILE="$LOG_DIR/backend.pids"

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:/opt/homebrew/bin:$PATH"

mkdir -p "$LOG_DIR"

if [ -f "$PID_FILE" ]; then
  echo "Stopping any previously tracked backend processes..."
  "$ROOT_DIR/scripts/stop-backend.sh" || true
fi

echo "1/3 Building all backend modules and installing common-contracts..."
if ! (cd "$BACKEND_DIR" && mvn -q -o install -DskipTests 2>/dev/null); then
  (cd "$BACKEND_DIR" && mvn -q install -DskipTests)
fi

start_service() {
  local module="$1"
  local port="$2"
  echo "Starting $module on port $port..."
  (
    cd "$BACKEND_DIR"
    nohup mvn -pl "$module" spring-boot:run > "$LOG_DIR/$module.log" 2>&1 &
    echo $! >> "$PID_FILE"
  )
}

: > "$PID_FILE"
echo "2/3 Launching Eureka Server..."
start_service "eureka-server" 8761
for _ in $(seq 1 30); do
  if curl -sf http://localhost:8761/ >/dev/null 2>&1; then
    break
  fi
  sleep 1
done

echo "3/3 Launching Microservices & API Gateway..."
start_service "config-instrument-service" 8084
start_service "alert-signal-service" 8083
start_service "market-feed-service" 8085
start_service "orderflow-engine-service" 8082
start_service "api-gateway" 8080

echo "Waiting for API Gateway routes via Eureka..."
for _ in $(seq 1 40); do
  if curl -sf http://localhost:8080/api/orderflow/summary >/dev/null 2>&1; then
    break
  fi
  sleep 1
done

echo ""
echo "All services ready!"
echo "  Eureka Dashboard : http://localhost:8761"
echo "  API Gateway      : http://localhost:8080"
echo "  Summary Check    : curl http://localhost:8080/api/orderflow/summary"
echo "  Logs directory   : $LOG_DIR"
echo "  Stop all         : ./scripts/stop-backend.sh"
