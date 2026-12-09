# IncidentIQ Observability Guide

## Local Stack Activation
Start the observability and Redis services alongside PostgreSQL & Kafka:
```bash
docker compose --profile observability up -d
```
Configure backend environment variables:
- `INCIDENTIQ_REDIS_ENABLED=true`
- `INCIDENTIQ_OTEL_ENABLED=true`
- `OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318/v1/traces`
- `INCIDENTIQ_METRICS_ALLOW_UNAUTHENTICATED=true` (local Prometheus scraping only; leave `false` in production so `/actuator/prometheus` requires `ROLE_ADMIN`)

## Exposed Telemetry Components
1. **Structured JSON Logs (`logback-spring.xml`)**: `prod` and `json-logs` profiles emit sanitized JSON lines with `correlationId`, `traceId`, and `spanId` via `StructuredJsonLogbackEncoder`.
2. **OpenTelemetry & Tempo (`infra/otel/collector-config.yml`, `infra/tempo/tempo.yml`)**: W3C tracing context + Kafka headers (`X-Correlation-Id`, `X-Trace-Id`) exported over OTLP HTTP/gRPC.
3. **Prometheus & Alertmanager (`infra/prometheus/`, `infra/alertmanager/`)**: Low-cardinality `incidentiq.*`, `http.server.requests`, `hikaricp.*`, and `jvm.*` metrics scraped at 15s intervals with 9 alert rules in `infra/prometheus/rules/incidentiq-alerts.yml`.
4. **Grafana Provisioning (`infra/grafana/dashboards/`)**: 12 provisioned dashboards covering Overview, HTTP API, Log Ingestion, Kafka & Outbox, Detection, AI Investigation, RAG, Notification Delivery, Redis Cache/Rate Limits, PostgreSQL/HikariCP, JVM, and SLO Error Budgets.
5. **Health Probes**: `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, plus `redisReliability`, `outboxBacklog`, and `capabilities` contributors.
