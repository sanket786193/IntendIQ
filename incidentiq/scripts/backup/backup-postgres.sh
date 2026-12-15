#!/usr/bin/env bash
set -euo pipefail

# IncidentIQ PostgreSQL + pgvector Logical Backup Script
# Usage: BACKUP_DIR=/var/backups/incidentiq ./scripts/backup/backup-postgres.sh

BACKUP_DIR="${BACKUP_DIR:-./backups/postgres}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
CONTAINER_NAME="${POSTGRES_CONTAINER:-incidentiq-postgres-prod}"
PG_USER="${POSTGRES_USER:-incidentiq}"
PG_DB="${POSTGRES_DB:-incidentiq}"
ENCRYPT_PASSPHRASE_FILE="${BACKUP_PASSPHRASE_FILE:-}"

mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"

TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
DUMP_FILE="${BACKUP_DIR}/incidentiq_${PG_DB}_${TIMESTAMP}.dump"
SHA_FILE="${DUMP_FILE}.sha256"

if ! docker ps --format '{{.Names}}' | grep -qx "$CONTAINER_NAME"; then
  echo "ERROR: PostgreSQL container '$CONTAINER_NAME' is not running." >&2
  exit 1
fi

echo "Starting logical backup of database '${PG_DB}'..."
docker exec -e PGPASSWORD="${POSTGRES_PASSWORD:-}" "$CONTAINER_NAME" \
  pg_dump -U "$PG_USER" -d "$PG_DB" --format=custom --compress=6 --no-owner --no-privileges \
  > "$DUMP_FILE"

if [ -n "$ENCRYPT_PASSPHRASE_FILE" ]; then
  if [ ! -f "$ENCRYPT_PASSPHRASE_FILE" ]; then
    echo "ERROR: BACKUP_PASSPHRASE_FILE '$ENCRYPT_PASSPHRASE_FILE' not found." >&2
    rm -f "$DUMP_FILE"
    exit 1
  fi
  openssl enc -aes-256-cbc -pbkdf2 -salt -in "$DUMP_FILE" -out "${DUMP_FILE}.enc" -pass "file:${ENCRYPT_PASSPHRASE_FILE}"
  rm -f "$DUMP_FILE"
  DUMP_FILE="${DUMP_FILE}.enc"
  SHA_FILE="${DUMP_FILE}.sha256"
fi

sha256sum "$DUMP_FILE" > "$SHA_FILE"
chmod 600 "$DUMP_FILE" "$SHA_FILE"

echo "Backup completed: ${DUMP_FILE}"
find "$BACKUP_DIR" -type f \( -name "incidentiq_*.dump*" \) -mtime +"$RETENTION_DAYS" -delete
echo "Retention cleanup applied (>${RETENTION_DAYS} days removed)."
