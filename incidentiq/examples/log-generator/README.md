# IncidentIQ Demo Log Generator, Event-Driven Demo & Benchmark

This directory contains the standalone Java 21 log shipper utility (`LogGenerator.java`) and reproducible `k6` load script (`benchmark.js`).

## Prerequisites

1. Start local infrastructure (`PostgreSQL` + `Apache Kafka KRaft`):
   ```powershell
   docker compose up -d
   # Optional local Kafka UI:
   docker compose --profile ui up -d
   ```
2. Run IncidentIQ (`dev` profile applies Flyway `V1`–`V5` and provisions `incidentiq.logs.ingested.v1` + `incidentiq.logs.ingested.v1.DLT`).
3. Create a service credential (`POST /api/v1/projects/{projectId}/services/{serviceId}/credentials`):
   ```powershell
   $env:INCIDENTIQ_BASE_URL = "http://localhost:8080"
   $env:INCIDENTIQ_API_KEY  = "iiq_prod_xxxxxxxxxxxx.yyyyyyyyyyyyyyyy"
   ```

## 1. Run Phase 05 End-to-End Demo Workflow

1. **Ingest normal traffic, error bursts, and duplicate retries**:
   ```powershell
   java examples/log-generator/LogGenerator.java --mode=phase5-demo
   ```
2. **Observe outbox records & processed projections in PostgreSQL**:
   ```powershell
   docker exec -it incidentiq-postgres psql -U incidentiq -d incidentiq -c "SELECT status, COUNT(*) FROM outbox_events GROUP BY status;"
   docker exec -it incidentiq-postgres psql -U incidentiq -d incidentiq -c "SELECT level, COUNT(*) FROM processed_log_projections GROUP BY level;"
   docker exec -it incidentiq-postgres psql -U incidentiq -d incidentiq -c "SELECT consumer_name, COUNT(*) FROM consumer_receipts GROUP BY consumer_name;"
   ```
3. **Observe published Kafka messages**:
   ```powershell
   docker exec -it incidentiq-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic incidentiq.logs.ingested.v1 --from-beginning --max-messages 5
   ```
4. **Simulate temporary Kafka downtime & automatic recovery**:
   ```powershell
   docker compose stop kafka
   java examples/log-generator/LogGenerator.java --mode=single --count=10 --concurrency=2
   docker exec -it incidentiq-postgres psql -U incidentiq -d incidentiq -c "SELECT status, COUNT(*) FROM outbox_events GROUP BY status;"
   # Observe PENDING outbox accumulation while ingestion API still returns 201 Created
   docker compose start kafka
   # Wait ~5s then re-check outbox_events -> PENDING drains to PUBLISHED
   ```
5. **Simulate controlled consumer failure -> Dead Letter Topic -> Admin Replay**:
   - Send a malformed/unparseable record locally into `incidentiq.logs.ingested.v1` (dev only):
     ```powershell
     echo '{"invalid":true}' | docker exec -i incidentiq-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic incidentiq.logs.ingested.v1
     ```
   - Inspect the sanitized DLT envelope:
     ```powershell
     docker exec -it incidentiq-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic incidentiq.logs.ingested.v1.DLT --from-beginning --max-messages 1
     ```
   - Trigger authorized admin replay for a `FAILED` outbox event (requires ADMIN JWT; already-processed events are skipped safely):
     ```powershell
     curl -X POST "$env:INCIDENTIQ_BASE_URL/api/v1/admin/messaging/replay/<outbox-event-id>" -H "Authorization: Bearer $ADMIN_JWT" -H "Content-Type: application/json" -d '{"reason":"Broker recovered after incident"}'
     ```

## 1b. Run Phase 06 Rule-Based Detection Demo Scenarios

1. Initialize default detection rules on your project (OWNER/MAINTAINER JWT):
   ```powershell
   curl -X POST "$env:INCIDENTIQ_BASE_URL/api/v1/projects/$PROJECT_ID/detection-rules/defaults" -H "Authorization: Bearer $USER_JWT"
   ```
2. Generate Scenarios A–E (6 grouped DB timeouts with variable IDs, 100 HTTP requests at 15% 500 rate, 12 slow requests > 2000ms, 1 FATAL OutOfMemoryError):
   ```powershell
   java examples/log-generator/LogGenerator.java --mode=phase6-demo
   ```
3. Inspect created detection candidates & bounded sanitized evidence:
   ```powershell
   curl -s "$env:INCIDENTIQ_BASE_URL/api/v1/projects/$PROJECT_ID/detections" -H "Authorization: Bearer $USER_JWT"
   curl -s "$env:INCIDENTIQ_BASE_URL/api/v1/projects/$PROJECT_ID/detections/<candidate-id>/evidence" -H "Authorization: Bearer $USER_JWT"
   ```
4. Inspect emitted `INCIDENT_DETECTED` events on Kafka:
   ```powershell
   docker exec -it incidentiq-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic incidentiq.incidents.detected.v1 --from-beginning --max-messages 4
   ```

## 1c. Run Phase 07 Incident Lifecycle End-to-End Demo

1. Generate 6 related database connection timeout logs for Payment Service:
   ```powershell
   java examples/log-generator/LogGenerator.java --mode=phase7-demo
   ```
2. Follow the complete 12-step incident acknowledgment, assignment, investigation, evidence attachment, mitigation, resolution, statistics (`MTTA`/`MTTR`), reopening, and timeline verification walkthrough in [docs/operations/incident-management-demo.md](../../docs/operations/incident-management-demo.md) or import [docs/api/incidentiq-incidents.postman_collection.json](../../docs/api/incidentiq-incidents.postman_collection.json).

## 1d. Run Phase 08 AI-Powered Root Cause Analysis Demo Scenarios

1. Generate Phase 08 telemetry scenarios (DB connection pool saturation, generic HTTP 500 insufficient evidence, and prompt-injection/secret-redaction safety test):
   ```powershell
   java examples/log-generator/LogGenerator.java --mode=phase8-demo
   ```
2. Configure your AI provider (`OPENAI` with `OPENAI_API_KEY` or local `OLLAMA` via `docker compose --profile ai up -d` or `incidentiq.ai.default-provider`), then inspect automatic or manual investigations using [docs/api/incidentiq-analysis.postman_collection.json](../../docs/api/incidentiq-analysis.postman_collection.json).

## 2. Run the Performance Benchmark (`k6`)

```powershell
k6 run -e INCIDENTIQ_BASE_URL=http://localhost:8080 -e INCIDENTIQ_API_KEY=$env:INCIDENTIQ_API_KEY -e VUS=8 -e BATCH_SIZE=100 -e DURATION=30s examples/log-generator/benchmark.js
```

## Observed Benchmark Status

- Live throughput/latency against PostgreSQL + Kafka KRaft is **not yet measured (`BLOCKED`)** in this workspace because Docker Desktop daemon is not running.
