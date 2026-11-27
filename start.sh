#!/usr/bin/env bash
# start.sh — local dev: postgres, rabbitmq, mailhog + 3 Spring services + React
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

LOG_DIR="$ROOT/.logs"
mkdir -p "$LOG_DIR"

echo "→ Starting infrastructure (postgres, rabbitmq, mailhog)…"
docker compose up -d

echo "→ Waiting for Postgres to accept connections…"
for i in {1..30}; do
  if docker exec med-postgres pg_isready -U meduser -d postgres >/dev/null 2>&1; then
    echo "  Postgres ready."
    break
  fi
  sleep 1
  if [ "$i" -eq 30 ]; then
    echo "✗ Postgres did not become ready in 30s. Check: docker compose logs postgres" >&2
    exit 1
  fi
done

echo "→ Waiting for RabbitMQ…"
for i in {1..30}; do
  if docker exec med-rabbitmq rabbitmq-diagnostics -q ping >/dev/null 2>&1; then
    echo "  RabbitMQ ready."
    break
  fi
  sleep 1
  if [ "$i" -eq 30 ]; then
    echo "✗ RabbitMQ did not become ready in 30s. Check: docker compose logs rabbitmq" >&2
    exit 1
  fi
done

start_service() {
  local name="$1" path="$2" port="$3"
  echo "→ Starting $name on :$port (log: .logs/$name.log)…"
  nohup mvn -q -f "$path" spring-boot:run \
    -Dspring-boot.run.arguments="--server.port=$port" \
    > "$LOG_DIR/$name.log" 2>&1 &
  echo $! > "$LOG_DIR/$name.pid"
}

start_service user-service      user-service/pom.xml      8081
start_service consult-service   consult-service/pom.xml   8082
start_service email-service     email-service/pom.xml     8083

wait_http() {
  local name="$1" url="$2"
  echo "→ Waiting for $name to respond on $url…"
  for i in {1..60}; do
    if curl -sf -o /dev/null "$url"; then
      echo "  $name up."
      return 0
    fi
    sleep 1
  done
  echo "✗ $name did not become ready. Check: tail -50 $LOG_DIR/$name.log" >&2
  return 1
}

wait_http user-service    http://localhost:8081/api/users        || exit 1
wait_http consult-service http://localhost:8082/api/consultations || exit 1
wait_http email-service   http://localhost:8083/actuator/health  || true  # optional endpoint

echo "→ Starting React dev server on :5173 (log: .logs/frontend.log)…"
( cd frontend && nohup npm run dev > "$LOG_DIR/frontend.log" 2>&1 & echo $! > "$LOG_DIR/frontend.pid" )

echo
echo "✔ All up."
echo "  React   : http://localhost:5173"
echo "  MailHog : http://localhost:8025"
echo "  Logs    : $LOG_DIR"
echo
echo "  To seed data: ./seed.sh"
echo "  To stop    : ./stop.sh"