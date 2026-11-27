#!/usr/bin/env bash
# stop-k8s.sh — tear down the medconsult stack from minikube
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

NS=medconsult
LOG_DIR="$ROOT/.k8s-logs"
WIPE="${1:-}"

# ---------- 1. Port-forwards ----------
if [ -d "$LOG_DIR" ]; then
  echo "→ Stopping tracked port-forwards…"
  for pid_file in "$LOG_DIR"/*.pid; do
    [ -f "$pid_file" ] || continue
    pid=$(cat "$pid_file" 2>/dev/null || true)
    if [ -n "${pid:-}" ] && kill -0 "$pid" 2>/dev/null; then
      kill "$pid" 2>/dev/null || true
    fi
    rm -f "$pid_file"
  done
fi
# Catch any orphan forwards
pkill -f "kubectl port-forward.*$NS" 2>/dev/null || true

# ---------- 2. Namespace existence check ----------
if ! kubectl get namespace "$NS" >/dev/null 2>&1; then
  echo "Namespace $NS does not exist — nothing to stop."
  exit 0
fi

if [ "$WIPE" = "--wipe" ]; then
  # ---------- 3a. Full wipe: delete namespace + PVCs ----------
  echo "→ Deleting namespace $NS (removes Deployments, Services, Secrets, PVCs)…"
  kubectl delete namespace "$NS" --ignore-not-found=true --wait=true
  echo "  Namespace deleted. PVCs on the host storage class may still exist:"
  kubectl get pvc -A 2>/dev/null | grep "$NS" || true
  echo "  To remove lingering PVs: kubectl get pv | grep $NS"
else
  # ---------- 3b. Soft stop: clear DB in-place ----------
  echo "→ Clearing PostgreSQL data (namespace and PVC preserved)…"

  PG_POD=$(kubectl get pod -n "$NS" -l app=postgres -o jsonpath='{.items[0].metadata.name}' 2>/dev/null || true)

  if [ -z "$PG_POD" ]; then
    echo "  Postgres Pod not found. Is it running? Skipping DB clear." >&2
  else
    for DB in userdb consultationdb; do
      echo "  Clearing database $DB…"
      kubectl exec -n "$NS" "$PG_POD" -- \
        psql -U meduser -d "$DB" -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;" \
        >/dev/null 2>&1 || echo "    (failed — continuing)"
    done
  fi

  # ---------- 4. Scale app deployments to 0 (preserves config) ----------
  echo "→ Scaling app deployments to 0…"
  for d in user-service consult-service email-service frontend; do
    kubectl scale deployment/"$d" -n "$NS" --replicas=0 >/dev/null 2>&1 || true
  done

  # ---------- 5. Leave infra running (postgres, rabbitmq, mailhog) ----------
  echo "  Postgres, RabbitMQ, and MailHog remain running."
fi

echo
if [ "$WIPE" = "--wipe" ]; then
  echo "✔ Stopped and wiped. Next start: ./start-k8s.sh"
else
  echo "✔ Stopped (data cleared). Next start: ./start-k8s.sh (then ./seed.sh)"
fi