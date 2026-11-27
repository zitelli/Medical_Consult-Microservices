#!/usr/bin/env bash
# dev.sh — unified entry point
set -euo pipefail

MODE="${MODE:-local}"           # export MODE=k8s to switch
CMD="${1:-}"; shift || true

case "$MODE:$CMD" in
  local:start)  exec ./start.sh        "$@" ;;
  local:stop)   exec ./stop.sh         "$@" ;;
  k8s:start)    exec ./start-k8s.sh    "$@" ;;
  k8s:stop)     exec ./stop-k8s.sh     "$@" ;;
  *) echo "Usage: MODE={local|k8s} $0 {start|stop} [--wipe]" >&2; exit 2 ;;
esac