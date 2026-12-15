#!/usr/bin/env bash
set -euo pipefail

# Safely resets ONLY the synthetic demo project created by seed-demo-data.sh (archives project + deletes local demo state file).
# Never deletes or truncates non-demo database records.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
STATE_FILE="${SCRIPT_DIR}/.demo-state.json"

if [ ! -f "$STATE_FILE" ]; then
  echo "No active demo state file (${STATE_FILE}) found. Nothing to reset."
  exit 0
fi

API_BASE="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['apiBase'])")"
PROJECT_ID="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['projectId'])")"
DEMO_EMAIL="${DEMO_EMAIL:-sre-demo@incidentiq.local}"
DEMO_PASSWORD="${DEMO_PASSWORD:-DemoPass123!Secure}"

LOGIN_JSON="$(curl -fsS -X POST "${API_BASE}/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${DEMO_EMAIL}\",\"password\":\"${DEMO_PASSWORD}\"}")"
ACCESS_TOKEN="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["accessToken"])' <<< "$LOGIN_JSON")"

echo "Archiving synthetic demo project ${PROJECT_ID}..."
curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/archive" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" >/dev/null

rm -f "$STATE_FILE"
echo "Demo project archived and ${STATE_FILE} removed cleanly."
