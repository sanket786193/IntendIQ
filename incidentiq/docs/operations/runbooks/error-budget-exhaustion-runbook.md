# Runbook: SLO Error Budget Exhaustion

## Detection Signals
- Alert: `IncidentIqErrorBudgetFastBurn` (`incidentiq_slo_error_budget_burn_ratio > 1.0`)
- Negative `incidentiq_slo_error_budget_remaining_requests`.

## Response Policy
1. Identify which SLO burned: `api_availability` (99.9%), `ingestion_availability` (99.95%), or `detection_latency_sli` (99.5%).
2. Note: HTTP `4xx` / `429` client rejections are excluded from availability failure budget; only `>= 500` server failures count against error budget.
3. Pause risky schema/config changes and execute the corresponding dependency runbook (`postgresql-outage`, `hikaricp-exhaustion`, `redis-outage`, or `latency-spike`).
4. Conduct blameless postmortem documenting root cause, detection lag, and preventative actions.
