# SLOs & Error Budget Methodology

## Core SLIs & Objectives
Tracked continuously by `SloErrorBudgetMetrics` (`com.incidentiq.monitoring.metrics`):
- **API Availability (`api_availability`)**: `99.9%` non-5xx responses across `/api/v1/**` (excluding `4xx` / `429` client/rate-limit rejections).
- **Log Ingestion Durability (`ingestion_availability`)**: `99.95%` non-5xx synchronous ingestion acceptance at `/api/v1/logs/ingest**`.
- **Detection Pipeline Latency (`detection_latency_sli`)**: `99.5%` evaluations completing within target threshold.

## Error Budget Calculation (`SloDefinitions.calculateErrorBudget`)
- `allowedFailedRequests = eligibleRequests * ((100.0 - targetSuccessPercent) / 100.0)`
- `remainingErrorBudgetRequests = allowedFailedRequests - failedRequests`
- `burnRatio = failedRequests / allowedFailedRequests`

Exported Prometheus gauges:
- `incidentiq_slo_error_budget_remaining_requests{slo="..."}`
- `incidentiq_slo_error_budget_burn_ratio{slo="..."}`
- `incidentiq_slo_events_eligible_total{slo="..."}`
- `incidentiq_slo_events_failed_total{slo="..."}`
