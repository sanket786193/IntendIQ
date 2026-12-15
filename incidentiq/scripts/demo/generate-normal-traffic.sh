#!/usr/bin/env bash
set -euo pipefail

# Generates synthetic normal INFO/WARN request traffic into the demo Payment Service.
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
STATE_FILE="${SCRIPT_DIR}/.demo-state.json"

[ ! -f "$STATE_FILE" ] && { echo "ERROR: Run seed-demo-data.sh first." >&2; exit 1; }
API_BASE="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['apiBase'])")"
PAY_KEY="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['paymentApiKey'])")"

NOW_UTC="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
echo "Ingesting synthetic normal traffic batch to ${API_BASE}/api/v1/logs/ingest/batch ..."

curl -fsS -X POST "${API_BASE}/api/v1/logs/ingest/batch" \
  -H "X-IncidentIQ-API-Key: ${PAY_KEY}" \
  -H "Content-Type: application/json" \
  -d "{
    \"batchId\": \"demo-normal-$(date +%s)\",
    \"logs\": [
      {\"eventId\":\"demo-ok-1-$(date +%s)\",\"level\":\"INFO\",\"message\":\"Checkout authorization succeeded in 42ms\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-ok-001\",\"attributes\":{\"httpStatus\":200,\"latencyMs\":42}},
      {\"eventId\":\"demo-ok-2-$(date +%s)\",\"level\":\"INFO\",\"message\":\"Payment settled via stripe gateway in 68ms\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-ok-002\",\"attributes\":{\"httpStatus\":200,\"latencyMs\":68}},
      {\"eventId\":\"demo-ok-3-$(date +%s)\",\"level\":\"WARN\",\"message\":\"Retryable upstream gateway latency 480ms\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-ok-003\",\"attributes\":{\"httpStatus\":200,\"latencyMs\":480}}
    ]
  }"

echo ""
echo "Normal traffic ingested."
