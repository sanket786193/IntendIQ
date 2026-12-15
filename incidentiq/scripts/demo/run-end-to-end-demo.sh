#!/usr/bin/env bash
set -euo pipefail

# End-to-End Local IncidentIQ Demonstration Script
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/../.." && pwd)"
STATE_FILE="${SCRIPT_DIR}/.demo-state.json"

echo "=== 1. Verifying local infrastructure (compose.yml) ==="
if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then
  (cd "$ROOT_DIR" && docker compose up -d postgres kafka redis)
else
  echo "Docker daemon unavailable or skipped; assuming local backend is already running on API_BASE=${API_BASE:-http://127.0.0.1:8080}."
fi

echo "=== 2. Seeding synthetic E-Commerce Platform demo dataset ==="
"${SCRIPT_DIR}/seed-demo-data.sh"

echo "=== 3. Generating normal traffic ==="
"${SCRIPT_DIR}/generate-normal-traffic.sh"

echo "=== 4. Generating controlled failure burst ==="
"${SCRIPT_DIR}/generate-incident.sh"

API_BASE="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['apiBase'])")"
PROJECT_ID="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['projectId'])")"
DEMO_EMAIL="${DEMO_EMAIL:-sre-demo@incidentiq.local}"
DEMO_PASSWORD="${DEMO_PASSWORD:-DemoPass123!Secure}"

LOGIN_JSON="$(curl -fsS -X POST "${API_BASE}/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${DEMO_EMAIL}\",\"password\":\"${DEMO_PASSWORD}\"}")"
ACCESS_TOKEN="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["accessToken"])' <<< "$LOGIN_JSON")"

echo "=== 5. Polling for automatically detected incident ==="
INCIDENT_ID=""
for _ in $(seq 1 15); do
  INC_LIST="$(curl -fsS "${API_BASE}/api/v1/projects/${PROJECT_ID}/incidents?status=OPEN" \
    -H "Authorization: Bearer ${ACCESS_TOKEN}")"
  INCIDENT_ID="$(python3 -c 'import json,sys; items=json.loads(sys.stdin.read()).get("content",[]); print(items[0]["id"] if items else "")' <<< "$INC_LIST")"
  [ -n "$INCIDENT_ID" ] && break
  sleep 2
done

echo "Detected incident ID: ${INCIDENT_ID:-pending_async_pipeline}"
if [ -n "$INCIDENT_ID" ]; then
  echo "=== 6. Triggering AI investigation & querying dashboard ==="
  curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/incidents/${INCIDENT_ID}/analyses" \
    -H "Authorization: Bearer ${ACCESS_TOKEN}" \
    -H "Content-Type: application/json" \
    -d '{"investigationType":"ROOT_CAUSE_ANALYSIS","reason":"Automated demo verification"}' || true

  curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/incidents/${INCIDENT_ID}/acknowledge" \
    -H "Authorization: Bearer ${ACCESS_TOKEN}" -H "Content-Type: application/json" -d '{"expectedVersion":0}' >/dev/null || true
fi

echo "=== 7. Fetching notifications & dashboard overview ==="
curl -fsS "${API_BASE}/api/v1/notifications?projectId=${PROJECT_ID}" -H "Authorization: Bearer ${ACCESS_TOKEN}"
echo ""
curl -fsS "${API_BASE}/api/v1/projects/${PROJECT_ID}/dashboard/overview?range=24H" -H "Authorization: Bearer ${ACCESS_TOKEN}"
echo ""
echo "End-to-end demonstration flow completed."
