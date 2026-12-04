# Log Ingestion Performance Testing & Benchmark Guide

## 1. Architecture Enablers for Throughput

- **JDBC Batch Persistence (`JdbcLogEventRepositoryAdapter`)**: Bypasses Hibernate dirty-checking and executes multi-row parameterized `INSERT INTO log_events (...) ON CONFLICT (service_id, event_id) DO NOTHING RETURNING event_id` in configurable chunk sizes (`incidentiq.ingestion.persistence.batch-size`, default `200`).
- **Pre-Deserialization Size Guard (`IngestionPayloadSizeFilter`)**: Drops oversized payloads (`> 2 MiB`) at servlet stream read time before Jackson allocates trees.
- **Bounded Cursor Search (`JdbcLogSearchAdapter`)**: Keyset `(occurred_at, id)` index scans and mandatory `<= 7 day` bounds for substring keyword searches.
- **Micrometer Observability (`MicrometerLogIngestionMetricsAdapter`)**: Tracks `incidentiq.ingestion.requests`, `events.received`, `events.inserted`, `events.duplicate`, `events.rejected`, `events.conflict`, `authentication.failures`, `rate_limit.rejected`, `retention.deleted`, `request.duration`, `db.duration`, and `batch.size`.

## 2. Reproducible Benchmark Assets

- Demo Java 21 traffic & stress shipper: [LogGenerator.java](file:///C:/Second-Project/incidentiq/incidentiq/examples/log-generator/LogGenerator.java)
- Configurable `k6` batch load script: [benchmark.js](file:///C:/Second-Project/incidentiq/incidentiq/examples/log-generator/benchmark.js)
- Setup and run instructions: [README.md](file:///C:/Second-Project/incidentiq/incidentiq/examples/log-generator/README.md)

## 3. Execution Status

> [!IMPORTANT]
> **Live Benchmark Status: NOT YET MEASURED (`BLOCKED` on inactive local Docker/PostgreSQL daemon)**.
> No throughput, CPU, or percentile latency figures are claimed until the `k6` script and Java `LogGenerator` are run against a live PostgreSQL instance.
