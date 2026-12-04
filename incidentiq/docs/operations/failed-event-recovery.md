# Failed Event Recovery Runbook

## 1. Diagnosing Failed Outbox Records

```sql
SELECT id, event_type, topic, attempt_count, replay_count, last_error, created_at
FROM outbox_events
WHERE status = 'FAILED'
ORDER BY created_at DESC
LIMIT 50;
```

## 2. Inspecting the Dead Letter Topic (`incidentiq.logs.ingested.v1.DLT`)

```powershell
docker exec -it incidentiq-kafka /opt/kafka/bin/kafka-console-consumer.sh `
  --bootstrap-server localhost:9092 `
  --topic incidentiq.logs.ingested.v1.DLT `
  --from-beginning --property print.headers=true --max-messages 10
```

DLT access must be restricted to platform operators; untrusted malformed consumer payloads are omitted from the JSON wrapper (`[UNTRUSTED_OR_INVALID_PAYLOAD_OMITTED]`) so PII/credentials are never exposed.

## 3. Executing Controlled Replay

After resolving root cause (broker recovery or schema/handler deployment):

```powershell
curl -X POST "http://localhost:8080/api/v1/admin/messaging/replay/<outbox-event-id>" `
  -H "Authorization: Bearer <ADMIN_JWT>" `
  -H "Content-Type: application/json" `
  -d '{"reason":"Root cause fixed; safe replay"}'
```

- Already-processed events (`consumer_receipts` match) return `SKIPPED_ALREADY_PROCESSED`.
- Exhausted replay budgets (`>= max-replay-count`) return `409 Conflict` requiring explicit engineering intervention.
