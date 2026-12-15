#!/usr/bin/env bash
set -euo pipefail

# Generates a controlled burst of synthetic DB connection failure / HTTP 500 logs to trigger detection & incident creation.
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
STATE_FILE="${SCRIPT_DIR}/.demo-state.json"

[ ! -f "$STATE_FILE" ] && { echo "ERROR: Run seed-demo-data.sh first." >&2; exit 1; }
API_BASE="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['apiBase'])")"
PAY_KEY="$(python3 -c "import json; print(json.load(open('${STATE_FILE}'))['paymentApiKey'])")"

NOW_UTC="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
RUN_TAG="$(date +%s)"
echo "Ingesting synthetic controlled failure burst (run=${RUN_TAG})..."

curl -fsS -X POST "${API_BASE}/api/v1/logs/ingest/batch" \
  -H "X-IncidentIQ-API-Key: ${PAY_KEY}" \
  -H "Content-Type: application/json" \
  -d "{
    \"batchId\": \"demo-fail-${RUN_TAG}\",
    \"logs\": [
      {\"eventId\":\"demo-err-1-${RUN_TAG}\",\"level\":\"ERROR\",\"message\":\"HikariPool-1 - Connection is not available, request timed out after 30000ms\",\"exceptionType\":\"java.sql.SQLTransientConnectionException\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-fail-${RUN_TAG}-1\",\"attributes\":{\"httpStatus\":500,\"latencyMs\":30012}},
      {\"eventId\":\"demo-err-2-${RUN_TAG}\",\"level\":\"ERROR\",\"message\":\"HikariPool-1 - Connection is not available, request timed out after 30000ms\",\"exceptionType\":\"java.sql.SQLTransientConnectionException\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-fail-${RUN_TAG}-2\",\"attributes\":{\"httpStatus\":500,\"latencyMs\":30005}},
      {\"eventId\":\"demo-err-3-${RUN_TAG}\",\"level\":\"ERROR\",\"message\":\"Checkout transaction aborted due to SQLTransientConnectionException\",\"exceptionType\":\"java.sql.SQLTransientConnectionException\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-fail-${RUN_TAG}-3\",\"attributes\":{\"httpStatus\":503,\"latencyMs\":30018}},
      {\"eventId\":\"demo-fatal-4-${RUN_TAG}\",\"level\":\"FATAL\",\"message\":\"Payment worker pool saturated; circuit breaker tripped\",\"exceptionType\":\"java.sql.SQLTransientConnectionException\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-fail-${RUN_TAG}-4\",\"attributes\":{\"httpStatus\":500,\"latencyMs\":30040}},
      {\"eventId\":\"demo-err-5-${RUN_TAG}\",\"level\":\"ERROR\",\"message\":\"Redis cache lookup timed out after 1500ms; falling back to PostgreSQL\",\"exceptionType\":\"io.lettuce.core.RedisCommandTimeoutException\",\"occurredAt\":\"${NOW_UTC}\",\"traceId\":\"trace-fail-${RUN_TAG}-5\",\"attributes\":{\"httpStatus\":500,\"latencyMs\":3010}}
    ]
  }"

echo ""
echo "Controlled failure burst ingested."
