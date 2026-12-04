# Messaging & Outbox Performance Testing Guide

## 1. Proposed Portfolio Targets (Unmeasured Without Live Docker/Kafka)

- **Ingestion Throughput**: `500–1,000` events/sec via batch ingestion (`batch-size: 100`, `concurrency: 4–8`).
- **Consumer Throughput**: Keeps steady-state `incidentiq.outbox.pending` bounded (`3` partitions, `concurrency=3`, `max.poll.records=50`).
- **End-to-End Latency**: Target `p95 < 2s` from HTTP `201/200` response through outbox poll (`1s` default, configurable down to `250ms`), Kafka `lz4` batch publish, and projection commit.

## 2. Reproducible Benchmark Execution

```powershell
docker compose up -d
# Configure service API key in $env:INCIDENTIQ_API_KEY
java examples/log-generator/LogGenerator.java --mode=phase5-demo
k6 run -e INCIDENTIQ_BASE_URL=http://localhost:8080 -e INCIDENTIQ_API_KEY=$env:INCIDENTIQ_API_KEY -e VUS=8 -e BATCH_SIZE=100 -e DURATION=30s examples/log-generator/benchmark.js
```

Metrics to capture from `/actuator/prometheus`:
- `incidentiq_outbox_pending`, `incidentiq_outbox_published_total`, `incidentiq_outbox_publish_duration_seconds`
- `incidentiq_kafka_consumer_processed_total`, `incidentiq_kafka_consumer_duplicates_total`, `incidentiq_kafka_consumer_processing_duration_seconds`
- `kafka_consumer_fetch_manager_records_lag_max`, `kafka_producer_record_send_total`

> [!IMPORTANT]
> **Current Status: `BLOCKED` / NOT YET MEASURED** — live Kafka + PostgreSQL benchmark runs require an active Docker daemon.
