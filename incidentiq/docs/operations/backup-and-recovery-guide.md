# IncidentIQ Backup, Restore & Disaster Recovery Guide

## 1. Recovery Objectives (Single-Host Deployment)

- **RPO (Recovery Point Objective)**: `<= 24 hours` with daily automated `pg_dump` backups (or `<= 1 hour` with hourly cron schedule).
- **RTO (Recovery Time Objective)**: `<= 30 minutes` for single-host restore of PostgreSQL + pgvector and container restart.

---

## 2. Scripts & Platform Commands

| Script | Purpose | Linux/macOS Usage |
|---|---|---|
| `scripts/backup/backup-postgres.sh` | Compressed custom-format `pg_dump` + SHA-256 + optional AES-256-CBC encryption + retention pruning | `BACKUP_DIR=/var/backups/incidentiq ./scripts/backup/backup-postgres.sh` |
| `scripts/backup/verify-backup.sh` | Verifies `.sha256`, `pg_restore --list` TOC, and optional isolated restore into a temporary DB (`--test-restore`) | `./scripts/backup/verify-backup.sh <dump_file> --test-restore` |
| `scripts/backup/restore-postgres.sh` | Restores dump (including `CREATE EXTENSION IF NOT EXISTS vector`) into an isolated DB; refuses primary overwrite without `--confirm-overwrite` | `./scripts/backup/restore-postgres.sh <dump_file> incidentiq_restore_verify` |

**Windows PowerShell Equivalent**:
```powershell
$ts = (Get-Date).ToUniversalTime().ToString("yyyyMMddTHHmmssZ")
docker exec -e PGPASSWORD=$env:POSTGRES_PASSWORD incidentiq-postgres-prod `
  pg_dump -U incidentiq -d incidentiq --format=custom --compress=6 --no-owner --no-privileges `
  > "backups\incidentiq_$ts.dump"
Get-FileHash "backups\incidentiq_$ts.dump" -Algorithm SHA256
```

---

## 3. Component-Specific Recovery Considerations

1. **PostgreSQL + pgvector**: `pg_dump --format=custom` preserves `knowledge_embeddings.embedding` (`VECTOR`) and generated `TSVECTOR` definitions. `restore-postgres.sh` ensures `CREATE EXTENSION IF NOT EXISTS vector;` runs before `pg_restore`.
2. **Transactional Outbox (`outbox_events`)**: Any `PENDING` or `RETRY_SCHEDULED` outbox rows restored from backup will be safely re-picked up by `OutboxPublishCoordinator` after startup.
3. **Pending Investigation, Indexing & Delivery Jobs**: Jobs left in `RUNNING` state at crash/backup time have bounded `claimed_until` leases and are automatically reset to `RETRY_SCHEDULED` by `recoverExpiredLeases()` (fixed in Phase 12 to execute atomically inside `TransactionTemplate`).
4. **Consumer Receipts (`consumer_receipts`)**: Restored receipts preserve idempotency across Kafka redeliveries for `30d` (`receipt-retention: 30d`).
5. **Apache Kafka**: `incidentiq_kafka_prod_data` persists committed topic logs (`7d` default retention). If Kafka volume is lost, recreate topics; already-committed PostgreSQL state remains authoritative and pending outbox rows can be re-published.
6. **Redis**: Redis acts purely as an ephemeral cache-aside store, rate-limit bucket store, and SSE pub/sub fan-out bus. On Redis loss or flush, caches self-rebuild transparently from PostgreSQL (`RedisCacheAsideAdapter`).

> **Verification Honesty Note**: Backup/restore scripts were created and syntax-checked, but an actual `pg_dump` + isolated `pg_restore` execution could not run in this environment because the Docker Desktop daemon is offline (`BLOCKED`).
