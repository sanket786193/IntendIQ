#!/usr/bin/env bash
set -euo pipefail

# IncidentIQ Production Preflight Checks
ENV_FILE="${ENV_FILE:-.env}"
COMPOSE_FILE="${COMPOSE_FILE:-compose.prod.yml}"
MIN_DISK_MB="${MIN_DISK_MB:-2048}"
MIN_MEM_MB="${MIN_MEM_MB:-2048}"

[ ! -f "$ENV_FILE" ] && { echo "ERROR: Missing $ENV_FILE (copy from .env.example)" >&2; exit 1; }
[ ! -f "$COMPOSE_FILE" ] && { echo "ERROR: Missing $COMPOSE_FILE" >&2; exit 1; }

command -v docker >/dev/null || { echo "ERROR: docker CLI not found" >&2; exit 1; }
docker compose version >/dev/null || { echo "ERROR: docker compose plugin not found" >&2; exit 1; }

set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

required_vars=(
  POSTGRES_PASSWORD
  REDIS_PASSWORD
  SERVICE_CREDENTIAL_HMAC_SECRET
  CORS_ALLOWED_ORIGIN
  INCIDENTIQ_APP_BASE_URL
  JWT_KEYS_DIR
)

for var in "${required_vars[@]}"; do
  val="${!var:-}"
  if [ -z "$val" ] || [[ "$val" == replace-with-* ]]; then
    echo "ERROR: Required env var $var is unset or still uses placeholder value." >&2
    exit 1
  fi
done

if [ "${#SERVICE_CREDENTIAL_HMAC_SECRET}" -lt 32 ]; then
  echo "ERROR: SERVICE_CREDENTIAL_HMAC_SECRET must be at least 32 characters." >&2
  exit 1
fi

if [ ! -f "${JWT_KEYS_DIR}/private.pem" ] || [ ! -f "${JWT_KEYS_DIR}/public.pem" ]; then
  echo "ERROR: JWT RSA keys missing in ${JWT_KEYS_DIR} (expected private.pem and public.pem)." >&2
  exit 1
fi

avail_kb="$(df -Pk . | awk 'NR==2 {print $4}')"
avail_mb=$((avail_kb / 1024))
if [ "$avail_mb" -lt "$MIN_DISK_MB" ]; then
  echo "ERROR: Available disk ${avail_mb} MiB is below required ${MIN_DISK_MB} MiB." >&2
  exit 1
fi

if [ -r /proc/meminfo ]; then
  total_mem_kb="$(awk '/MemTotal:/ {print $2}' /proc/meminfo)"
  total_mem_mb=$((total_mem_kb / 1024))
  if [ "$total_mem_mb" -lt "$MIN_MEM_MB" ]; then
    echo "WARNING: Host RAM (${total_mem_mb} MiB) is below recommended ${MIN_MEM_MB} MiB." >&2
  fi
fi

docker compose -f "$COMPOSE_FILE" config >/dev/null
echo "Preflight passed (disk=${avail_mb}MiB, compose config valid, secrets & JWT keys present)."
