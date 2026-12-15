#!/usr/bin/env bash
set -euo pipefail

# IncidentIQ Production Health Check Script
BASE_URL="${BASE_URL:-http://127.0.0.1:80}"
TIMEOUT_SECONDS="${TIMEOUT_SECONDS:-120}"
INTERVAL_SECONDS=3

elapsed=0
echo "Waiting for IncidentIQ readiness at ${BASE_URL}/actuator/health/readiness ..."
while [ "$elapsed" -lt "$TIMEOUT_SECONDS" ]; do
  if curl -fsS "${BASE_URL}/actuator/health/readiness" >/dev/null 2>&1 \
     && curl -fsS "${BASE_URL}/healthz" >/dev/null 2>&1; then
    echo "IncidentIQ backend readiness and frontend proxy health checks PASSED."
    exit 0
  fi
  sleep "$INTERVAL_SECONDS"
  elapsed=$((elapsed + INTERVAL_SECONDS))
done

echo "ERROR: IncidentIQ did not become ready within ${TIMEOUT_SECONDS}s." >&2
exit 1
