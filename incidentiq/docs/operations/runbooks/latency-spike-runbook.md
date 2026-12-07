# Runbook: API Latency Spike, Backpressure Shedding & Error Budget Exhaustion

## Detection Signals
- Alerts: `IncidentIqApiLatencyP99High`, `IncidentIqHighHttp5xxRate`, `IncidentIqBackpressureCritical`, `IncidentIqErrorBudgetFastBurn`
- Headers: HTTP `503 Service Overloaded` with `Retry-After` and `X-Backpressure-Level`.

## Triage Checklist
1. Inspect Grafana **Overview**, **HTTP API Performance**, and **SLOs & Error Budgets** dashboards (`infra/grafana/dashboards/`).
2. Identify whether saturation originates from:
   - HikariCP pool utilization (`hikaricp_connections_active`) -> follow `hikaricp-exhaustion-runbook.md`
   - Outbox backlog (`incidentiq_outbox_pending`) -> follow `outbox-backlog-runbook.md`
   - Redis latency/fallback (`incidentiq_cache_operations_total`) -> follow `redis-outage-runbook.md`
   - JVM Heap/GC (`jvm_memory_used_bytes`, `jvm_gc_pause_seconds_sum`) -> trigger thread/heap dump, inspect recent high-volume log queries or PDF parsing jobs.
3. When error budget burn ratio > 1.0, freeze non-essential config changes and prioritize stabilizing core ingestion & read paths.
