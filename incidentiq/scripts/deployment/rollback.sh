#!/usr/bin/env bash
set -euo pipefail

# IncidentIQ Controlled Application Rollback Script
# NOTE: Rolling back container images does NOT automatically revert Flyway database migrations.
# Always confirm backward schema compatibility or restore PostgreSQL from backup if destructive schema changes occurred.

usage() {
  echo "Usage: BACKEND_IMAGE=<previous-backend-image> FRONTEND_IMAGE=<previous-frontend-image> $0" >&2
  exit 1
}

[ -z "${BACKEND_IMAGE:-}" ] || [ -z "${FRONTEND_IMAGE:-}" ] && usage

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/../.." && pwd)"
COMPOSE_FILE="${COMPOSE_FILE:-compose.prod.yml}"

cd "$ROOT_DIR"

echo "WARNING: Application rollback does NOT revert applied Flyway migrations."
echo "Rolling back backend=${BACKEND_IMAGE} frontend=${FRONTEND_IMAGE}..."

docker compose -f "$COMPOSE_FILE" pull backend frontend || true
docker compose -f "$COMPOSE_FILE" up -d --no-deps backend frontend reverse-proxy

"${SCRIPT_DIR}/health-check.sh"
"${SCRIPT_DIR}/smoke-test.sh"
echo "Rollback verified cleanly."
