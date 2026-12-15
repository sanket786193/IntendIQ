#!/usr/bin/env bash
set -euo pipefail

# IncidentIQ Synthetic Demo Seeder (E-Commerce Platform)
# Seeds a synthetic demo user, project, 5 services, detection rules, runbooks, and a resolved historical incident.
# Stores created demo IDs in scripts/demo/.demo-state.json (gitignored / ephemeral) without touching other data.

API_BASE="${API_BASE:-http://127.0.0.1:8080}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
STATE_FILE="${SCRIPT_DIR}/.demo-state.json"
DEMO_EMAIL="${DEMO_EMAIL:-sre-demo@incidentiq.local}"
DEMO_PASSWORD="${DEMO_PASSWORD:-DemoPass123!Secure}"

require_cmd() { command -v "$1" >/dev/null || { echo "ERROR: '$1' is required." >&2; exit 1; }; }
require_cmd curl
require_cmd python3

echo "Waiting for backend readiness at ${API_BASE}/actuator/health/readiness ..."
curl -fsS "${API_BASE}/actuator/health/readiness" >/dev/null

echo "Registering/logging in synthetic demo user (${DEMO_EMAIL})..."
curl -s -o /dev/null -X POST "${API_BASE}/api/v1/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"firstName\":\"Demo\",\"lastName\":\"SRE\",\"email\":\"${DEMO_EMAIL}\",\"password\":\"${DEMO_PASSWORD}\"}" || true

LOGIN_JSON="$(curl -fsS -X POST "${API_BASE}/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${DEMO_EMAIL}\",\"password\":\"${DEMO_PASSWORD}\"}")"
ACCESS_TOKEN="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["accessToken"])' <<< "$LOGIN_JSON")"

echo "Creating synthetic project: E-Commerce Platform..."
PROJ_JSON="$(curl -fsS -X POST "${API_BASE}/api/v1/projects" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"name":"E-Commerce Platform","description":"Synthetic demonstration workspace for checkout, payment, inventory, auth, and notification telemetry."}')"
PROJECT_ID="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["id"])' <<< "$PROJ_JSON")"

create_service() {
  local name="$1" stack="$2"
  curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/services" \
    -H "Authorization: Bearer ${ACCESS_TOKEN}" \
    -H "Content-Type: application/json" \
    -d "{\"name\":\"${name}\",\"description\":\"Synthetic demo service\",\"environment\":\"PRODUCTION\",\"technologyStack\":\"${stack}\",\"serviceVersion\":\"2.4.0\"}"
}

PAY_SVC="$(create_service 'Payment Service' 'Java 21 / Spring Boot / PostgreSQL')"
ORD_SVC="$(create_service 'Order Service' 'Java 21 / Spring Boot / Kafka')"
INV_SVC="$(create_service 'Inventory Service' 'Java 21 / Spring Boot / Redis')"
AUTH_SVC="$(create_service 'Authentication Service' 'Java 21 / Spring Security / RS256')"
NOTIF_SVC="$(create_service 'Notification Service' 'Java 21 / SMTP / Webhook')"

PAY_ID="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["id"])' <<< "$PAY_SVC")"
ORD_ID="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["id"])' <<< "$ORD_SVC")"
INV_ID="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["id"])' <<< "$INV_SVC")"
AUTH_ID="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["id"])' <<< "$AUTH_SVC")"
NOTIF_ID="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["id"])' <<< "$NOTIF_SVC")"

echo "Issuing ingestion API keys for synthetic services..."
CRED_JSON="$(curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/services/${PAY_ID}/credentials" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"name":"payment-demo-shipper","expiresInDays":30}')"
PAY_KEY="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["apiKey"])' <<< "$CRED_JSON")"

echo "Initializing default detection rules..."
curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/detection-rules/defaults" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" >/dev/null

echo "Seeding synthetic runbooks & postmortems..."
curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/knowledge/documents" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "PostgreSQL HikariPool Connection Exhaustion Runbook (Synthetic Demo)",
    "documentType": "RUNBOOK",
    "category": "DATABASE",
    "environment": "PRODUCTION",
    "content": "# Symptoms\nHikariPool-1 - Connection is not available, request timed out after 30000ms.\nSQLTransientConnectionException in Payment Service checkout path.\n# Triage\n1. Inspect pg_stat_activity for idle-in-transaction sessions.\n2. Check HikariCP active vs max pool size metrics.\n# Remediation\n1. Terminate blocking idle transactions or scale read replicas.\n2. Verify connection leak detection threshold."
  }' >/dev/null

curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/knowledge/documents" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Postmortem INC-HIST-001: Redis Cluster Timeout & Kafka Consumer Lag (Synthetic Demo)",
    "documentType": "POSTMORTEM",
    "category": "CACHE",
    "environment": "PRODUCTION",
    "content": "# Root Cause\nRedis connection timeout triggered cache-aside fallback to PostgreSQL during flash sale, increasing HikariCP wait queue.\n# Resolution\nEnabled circuit breaker + jittered TTL cache warming and scaled consumer concurrency."
  }' >/dev/null

echo "Seeding synthetic historical resolved incident..."
HIST_INC="$(curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/incidents" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"serviceId\":\"${PAY_ID}\",\"title\":\"[Synthetic Demo] Historical HikariPool-1 timeout during flash checkout\",\"description\":\"Historical baseline incident for RAG resolution indexing\",\"severity\":\"HIGH\"}")"
HIST_ID="$(python3 -c 'import json,sys; print(json.loads(sys.stdin.read())["id"])' <<< "$HIST_INC")"
curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/incidents/${HIST_ID}/acknowledge" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" -H "Content-Type: application/json" -d '{"expectedVersion":0}' >/dev/null
curl -fsS -X POST "${API_BASE}/api/v1/projects/${PROJECT_ID}/incidents/${HIST_ID}/resolve" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" -H "Content-Type: application/json" \
  -d '{"summary":"Terminated blocking idle transaction in PostgreSQL and tuned HikariCP max lifetime","rootCause":"Long-running reporting query held row locks and exhausted HikariPool-1","rootCauseStatus":"CONFIRMED","resolutionCategory":"DATABASE_TUNING","expectedVersion":1}' >/dev/null

cat > "$STATE_FILE" <<EOF
{
  "apiBase": "${API_BASE}",
  "demoEmail": "${DEMO_EMAIL}",
  "projectId": "${PROJECT_ID}",
  "paymentServiceId": "${PAY_ID}",
  "orderServiceId": "${ORD_ID}",
  "inventoryServiceId": "${INV_ID}",
  "authServiceId": "${AUTH_ID}",
  "notificationServiceId": "${NOTIF_ID}",
  "paymentApiKey": "${PAY_KEY}",
  "historicalIncidentId": "${HIST_ID}"
}
EOF
chmod 600 "$STATE_FILE"
echo "Synthetic demo dataset seeded cleanly. State saved to ${STATE_FILE}."
