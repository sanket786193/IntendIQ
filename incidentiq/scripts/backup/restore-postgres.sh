#!/usr/bin/env bash
set -euo pipefail

# IncidentIQ PostgreSQL + pgvector Restore Script
# Safety: Requires explicit DUMP_FILE and TARGET_DB; refuses to overwrite primary DB without --confirm-overwrite.

usage() {
  echo "Usage: $0 <dump_file> [target_db] [--confirm-overwrite]" >&2
  exit 1
}

[ $# -lt 1 ] && usage
DUMP_FILE="$1"
TARGET_DB="${2:-incidentiq_restore_verify}"
CONFIRM_FLAG="${3:-}"

CONTAINER_NAME="${POSTGRES_CONTAINER:-incidentiq-postgres-prod}"
PG_USER="${POSTGRES_USER:-incidentiq}"
PRIMARY_DB="${POSTGRES_DB:-incidentiq}"
ENCRYPT_PASSPHRASE_FILE="${BACKUP_PASSPHRASE_FILE:-}"

[ ! -f "$DUMP_FILE" ] && { echo "ERROR: Backup file not found: $DUMP_FILE" >&2; exit 1; }

if [ "$TARGET_DB" = "$PRIMARY_DB" ] && [ "$CONFIRM_FLAG" != "--confirm-overwrite" ]; then
  echo "REFUSED: Restoring directly over primary DB '${PRIMARY_DB}' requires --confirm-overwrite." >&2
  exit 1
fi

SHA_FILE="${DUMP_FILE}.sha256"
if [ -f "$SHA_FILE" ]; then
  sha256sum -c "$SHA_FILE" >/dev/null
  echo "SHA-256 checksum verified."
fi

WORK_DUMP="$DUMP_FILE"
TEMP_DEC=""
if [[ "$DUMP_FILE" == *.enc ]]; then
  [ -z "$ENCRYPT_PASSPHRASE_FILE" ] && { echo "ERROR: Set BACKUP_PASSPHRASE_FILE to decrypt backup." >&2; exit 1; }
  TEMP_DEC="$(mktemp)"
  openssl enc -d -aes-256-cbc -pbkdf2 -in "$DUMP_FILE" -out "$TEMP_DEC" -pass "file:${ENCRYPT_PASSPHRASE_FILE}"
  WORK_DUMP="$TEMP_DEC"
fi

cleanup() {
  [ -n "$TEMP_DEC" ] && rm -f "$TEMP_DEC"
}
trap cleanup EXIT

echo "Preparing isolated target database '${TARGET_DB}'..."
docker exec -e PGPASSWORD="${POSTGRES_PASSWORD:-}" "$CONTAINER_NAME" \
  psql -U "$PG_USER" -d postgres -v ON_ERROR_STOP=1 \
  -c "CREATE DATABASE \"${TARGET_DB}\";" 2>/dev/null || true

docker exec -e PGPASSWORD="${POSTGRES_PASSWORD:-}" "$CONTAINER_NAME" \
  psql -U "$PG_USER" -d "$TARGET_DB" -v ON_ERROR_STOP=1 \
  -c "CREATE EXTENSION IF NOT EXISTS vector;"

echo "Restoring backup into '${TARGET_DB}'..."
docker exec -i -e PGPASSWORD="${POSTGRES_PASSWORD:-}" "$CONTAINER_NAME" \
  pg_restore -U "$PG_USER" -d "$TARGET_DB" --clean --if-exists --no-owner --no-privileges < "$WORK_DUMP"

echo "Validating restored schema and row counts..."
docker exec -e PGPASSWORD="${POSTGRES_PASSWORD:-}" "$CONTAINER_NAME" \
  psql -U "$PG_USER" -d "$TARGET_DB" -c "\dt" -c "SELECT count(*) AS flyway_migrations FROM flyway_schema_history;"

echo "Restore to '${TARGET_DB}' completed successfully."
