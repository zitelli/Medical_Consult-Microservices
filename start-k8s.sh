#!/usr/bin/env bash
# start-k8s.sh — deploy the medconsult stack to the local minikube cluster
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

NS=medconsult
LOG_DIR="$ROOT/.k8s-logs"
mkdir -p "$LOG_DIR"

# ---------- 1. Cluster ----------
echo "→ Ensuring minikube is running…"
if ! minikube status >/dev/null 2>&1; then
  minikube start --driver=docker
fi

echo "→ Enabling metrics-server (required by HPAs)…"
minikube addons enable metrics-server >/dev/null
# Wait for metrics-server to be ready
kubectl rollout status deployment/metrics-server -n kube-system --timeout=120s

# ---------- 2. Images ----------
echo "→ Building images into minikube's Docker daemon…"
eval "$(minikube docker-env)"
docker build -q -t user-service:1.0.0     ./user-service
docker build -q -t consult-service:1.0.0  ./consult-service
docker build -q -t email-service:1.0.0    ./email-service
docker build -q -t frontend:1.0.0         ./frontend

# ---------- 3. Manifests (infra first) ----------
echo "→ Applying namespace and secrets…"
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/01-secrets.yaml

echo "→ Applying infrastructure (postgres, rabbitmq)…"
kubectl apply -f k8s/02-postgres.yaml
kubectl apply -f k8s/03-rabbitmq.yaml
kubectl rollout status statefulset/postgres -n "$NS" --timeout=180s
kubectl rollout status deployment/rabbitmq  -n "$NS" --timeout=180s

# ---------- 4. App deployments (no replicas field) ----------
echo "→ Applying app deployments…"
kubectl apply -f k8s/04-user-service.yaml
kubectl apply -f k8s/05-consult-service.yaml
kubectl rollout status deployment/consult-service -n "$NS" --timeout=180s
# só então aplicar o email-service
kubectl apply -f k8s/06-email-service.yaml
kubectl rollout status deployment/email-service -n "$NS" --timeout=180s
kubectl apply -f k8s/07-frontend.yaml

# ---------- 5. HPAs (must come AFTER deployments) ----------
echo "→ Applying HorizontalPodAutoscalers…"
kubectl apply -f k8s/hpa-user-service.yaml
kubectl apply -f k8s/hpa-consult-service.yaml
kubectl apply -f k8s/hpa-email-service.yaml
kubectl apply -f k8s/hpa-frontend.yaml

for svc in user-service consult-service email-service frontend; do
  kubectl scale deployment/"$svc" --replicas=1 -n "$NS"
done

# ---------- 6. Wait for HPA to actually scale up ----------
echo "→ Waiting for HPAs to reach minReplicas (max 3 min)…"
for svc in user-service consult-service email-service frontend; do
  for i in $(seq 1 36); do
    ready=$(kubectl get deployment "$svc" -n "$NS" -o jsonpath='{.status.readyReplicas}' 2>/dev/null || echo 0)
    desired=$(kubectl get hpa "${svc}-hpa" -n "$NS" -o jsonpath='{.spec.minReplicas}' 2>/dev/null || echo 2)
    [ "${ready:-0}" -ge "${desired:-2}" ] && break
    sleep 5
  done
  echo "  $svc ready replicas: $(kubectl get deployment "$svc" -n "$NS" -o jsonpath='{.status.readyReplicas}')"
done

# ---------- 7. Port-forwards (background, tracked) ----------
echo "→ Stopping any previous port-forwards for this namespace…"
pkill -f "kubectl port-forward.*$NS" 2>/dev/null || true

echo "→ Starting port-forwards in background…"
start_pf() {
  local name="$1" svc="$2" local_port="$3" remote_port="$4"
  nohup kubectl port-forward "svc/$svc" "${local_port}:${remote_port}" -n "$NS" \
    > "$LOG_DIR/${name}-pf.log" 2>&1 &
  echo $! > "$LOG_DIR/${name}-pf.pid"
}

start_pf frontend         frontend         8080 80
start_pf mailhog          mailhog          8025 8025
start_pf user-service     user-service     8081 8081
start_pf consult-service  consult-service  8082 8082

sleep 2

# ---------- 8. Sanity check ----------
if ! curl -sf -o /dev/null "http://localhost:8080/"; then
  echo "✗ Frontend not responding on :8080 — check $LOG_DIR/frontend-pf.log" >&2
  exit 1
fi
if ! curl -sf -o /dev/null "http://localhost:8082/api/consultations"; then
  echo "✗ consult-service not responding on :8082 — check $LOG_DIR/consult-service-pf.log" >&2
  exit 1
fi

echo
echo "✔ Cluster up. Services healthy."
echo "  React   : http://localhost:8080"
echo "  MailHog : http://localhost:8025"
echo "  API     : http://localhost:8082/api/consultations"
echo "  Logs    : $LOG_DIR"
echo
echo "  Seed data : ./seed.sh"
echo "  Stop      : ./stop-k8s.sh"
echo "  Full wipe : ./stop-k8s.sh --wipe"