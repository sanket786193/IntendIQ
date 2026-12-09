# Runbook: Notification Channel Delivery Failure

## Detection Signals
- `incidentiq_circuitbreaker_state{breaker=~"notification:(smtp|slack|webhook)"} >= 2`
- Rising `incidentiq_notifications_deliveries_failed_total` or `incidentiq_notifications_deliveries_dlq_total`.

## Triage Steps
1. Check channel-specific breaker in `/actuator/health` -> `capabilities.details.circuitBreakers`.
2. Inspect `notification_delivery_attempts` table error codes (`SMTP_IO_ERROR`, `SLACK_HTTP_503`, `WEBHOOK_CIRCUIT_OPEN`, `SSRF_BLOCKED`).
3. Fix misconfigured SMTP credentials or downstream webhook endpoints; once target responds with 2xx/SMTP 250, `HALF_OPEN` probes restore `CLOSED` automatically.
4. Use project notification delivery retry API for failed deliveries.
