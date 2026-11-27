#!/usr/bin/env bash
# stop.sh — tear down local dev stack and wipe data
set -uo pipefail   # note: NOT -e — we want to keep going if one step fails

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

LOG_DIR="$ROOT/.logs"
WIPE="${1:-}"

kill_pid_file() {
  local f="$1"
  [ -f "$f" ] || return 0
  local pid
  pid="$(cat "$f" 2>/dev/null || true)"
  if [ -n "${pid:-}" ] && kill -0 "$pid" 2>/dev/null; then
    echo "  killing $f (pid $pid)…"
    kill "$pid" 2>/dev/null || true
    for _ in {1..10}; do
      kill -0 "$pid" 2>/dev/null || break
      sleep 0.3
    done
    kill -9 "$pid" 2>/dev/null || true
  fi
  rm -f "$f"
}

echo "→ Stopping React dev server…"
kill_pid_file "$LOG_DIR/frontend.pid"
# catch any orphaned vite/npm processes from this project
pkill -f "vite" 2>/dev/null || true

echo "→ Stopping Spring Boot services…"
kill_pid_file "$LOG_DIR/user-service.pid"
kill_pid_file "$LOG_DIR/consult-service.pid"
kill_pid_file "$LOG_DIR/email-service.pid"
# catch orphans on the target ports
for p in 8081 8082 8083; do
  pid=$(lsof -ti "tcp:$p" 2>/dev/null || true)
  [ -n "$pid" ] && kill -9 "$pid" 2>/dev/null || true
done

echo "→ Stopping containers…"
if [ "$WIPE" = "--wipe" ]; then
  echo "  removing volumes (DATA LOSS)…"
  docker compose down -v
else
  docker compose down
fi

if [ "$WIPE" = "--wipe" ]; then
  echo "→ Removing local build artifacts…"
  rm -rf user-service/target consult-service/target email-service/target
  rm -rf frontend/dist
  echo "→ Removing logs…"
  rm -rf "$LOG_DIR"
fi

echo
echo "✔ Stopped."
[ "$WIPE" = "--wipe" ] && echo "  Data volumes wiped." || echo "  Data preserved (use ./stop.sh --wipe to drop volumes)."