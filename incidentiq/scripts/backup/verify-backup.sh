#!/usr/bin/env bash
set -euo pipefail

# Verifies backup integrity (SHA-256 + pg_restore archive TOC listing + optional isolated restore test).
# Usage: ./scripts/backup/verify-backup.sh <dump_file> [--test-restore]

[ $# -lt 1 ] && { echo "Usage: $0 <dump_file> [--test-restore]" >&2; exit 1; }
DUMP_FILE="$1"
TEST_RESTORE="${2:-}"
CONTAINER_NAME="${POSTGRES_CONTAINER:-incidentiq-postgres-prod}"

[ ! -f "$DUMP_FILE" ] && { echo "ERROR: Backup file not found: $DUMP_FILE" >&2; exit 1; }

if [ -f "${DUMP_FILE}.sha256" ]; then
  sha256sum -c "${DUMP_FILE}.sha256"
else
  echo "WARNING: No .sha256 checksum file found alongside $DUMP_FILE" >&2
fi

if [[ "$DUMP_FILE" != *.enc ]]; then
  if docker ps --format '{{.Names}}' | grep -qx "$CONTAINER_NAME"; then
    docker exec -i "$CONTAINER_NAME" pg_restore --list < "$DUMP_FILE" >/dev/null
    echo "pg_restore archive table-of-contents verified cleanly."
  else
    echo "Postgres container '$CONTAINER_NAME' not running; skipped pg_restore --list."
  fi
fi

if [ "$TEST_RESTORE" = "--test-restore" ]; then
  SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
  VERIFY_DB="incidentiq_verify_$(date -u +%s)"
  "$SCRIPT_DIR/restore-postgres.sh" "$DUMP_FILE" "$VERIFY_DB"
  docker exec -e PGPASSWORD="${POSTGRES_PASSWORD:-}" "$CONTAINER_NAME" \
    psql -U "${POSTGRES_USER:-incidentiq}" -d postgres -c "DROP DATABASE IF EXISTS \"${VERIFY_DB}\";"
  echo "Isolated restore verification database '${VERIFY_DB}' verified and cleaned up."
fi
