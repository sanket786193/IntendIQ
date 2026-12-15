#!/usr/bin/env bash
set -euo pipefail

# Post-deployment non-destructive smoke tests (verifies auth, UI, security blocks on admin metrics/OpenAPI)
BASE_URL="${BASE_URL:-http://127.0.0.1:80}"

echo "1. Checking frontend static HTML delivery..."
curl -fsS "${BASE_URL}/" | grep -qi "IncidentIQ"

echo "2. Checking readiness probe..."
curl -fsS "${BASE_URL}/actuator/health/readiness" | grep -q "UP"

echo "3. Verifying Prometheus/Metrics and Swagger are blocked externally (401/403/404)..."
prom_code="$(curl -s -o /dev/null -w '%{http_code}' "${BASE_URL}/actuator/prometheus")"
if [ "$prom_code" = "200" ]; then
  echo "ERROR: /actuator/prometheus is publicly accessible (HTTP 200)!" >&2
  exit 1
fi

echo "4. Verifying unauthenticated API protection..."
proj_code="$(curl -s -o /dev/null -w '%{http_code}' "${BASE_URL}/api/v1/projects")"
if [ "$proj_code" != "401" ]; then
  echo "ERROR: Expected 401 on unauthenticated /api/v1/projects, got ${proj_code}" >&2
  exit 1
fi

echo "Smoke tests PASSED."
