#!/usr/bin/env bash
set -euo pipefail

# IncidentIQ Single-Host Production Deployment Script
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/../.." && pwd)"
COMPOSE_FILE="${COMPOSE_FILE:-compose.prod.yml}"
RELEASE_LOG="${RELEASE_LOG:-${ROOT_DIR}/.deployment-history.log}"

cd "$ROOT_DIR"

echo "=== Step 1: Preflight validation ==="
"${SCRIPT_DIR}/preflight.sh"

echo "=== Step 2: Backup existing database if Postgres is already running ==="
if docker ps --format '{{.Names}}' | grep -qx "${POSTGRES_CONTAINER:-incidentiq-postgres-prod}"; then
  "${ROOT_DIR}/scripts/backup/backup-postgres.sh"
fi

echo "=== Step 3: Pull or build release images ==="
if [ "${PULL_IMAGES:-false}" = "true" ]; then
  docker compose -f "$COMPOSE_FILE" pull backend frontend
else
  docker compose -f "$COMPOSE_FILE" build backend frontend
fi

echo "=== Step 4: Start infrastructure dependencies ==="
docker compose -f "$COMPOSE_FILE" up -d postgres kafka redis
docker compose -f "$COMPOSE_FILE" up -d backend frontend reverse-proxy

echo "=== Step 5: Verify readiness and run smoke tests ==="
"${SCRIPT_DIR}/health-check.sh"
"${SCRIPT_DIR}/smoke-test.sh"

BACKEND_ID="$(docker inspect --format='{{.Image}}' incidentiq-backend 2>/dev/null || echo 'unknown')"
FRONTEND_ID="$(docker inspect --format='{{.Image}}' incidentiq-frontend 2>/dev/null || echo 'unknown')"
printf '%s | backend=%s | frontend=%s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$BACKEND_ID" "$FRONTEND_ID" >> "$RELEASE_LOG"

echo "Deployment completed and recorded in ${RELEASE_LOG}."
