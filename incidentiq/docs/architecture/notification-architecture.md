# Phase 10 — Event-Driven Notification, SSE & Dashboard Architecture

## 1. Notification Pipeline (`com.incidentiq.notification`)
- **Kafka Consumption**: `KafkaNotificationConsumer` consumes `incidentiq.incidents.created.v1`, `incidentiq.incidents.updated.v1`, `incidentiq.analysis.completed.v1`, `incidentiq.analysis.failed.v1`, `incidentiq.knowledge.indexing.completed.v1`, and `incidentiq.knowledge.indexing.failed.v1` using `ConsumerReceiptRepositoryPort` idempotency.
- **Recipient & Preference Evaluation (`NotificationRoutingService`)**:
  - Resolves active project members via `ProjectAccessPort.listProjectMemberSummaries` and `UserLookupPort.findIdentitiesByIds`, filtering out disabled/locked accounts.
  - Evaluates project-level preference override before global user default, checking subscribed event types, minimum severity, and `QuietHoursEvaluator` (supporting same-day and midnight-spanning windows e.g. `22:00`–`07:00` plus `CRITICAL` bypass).
  - Persists deduplicated `notifications` inbox items (`uq_notifications_recipient_event`) and durable `notification_deliveries` (`PENDING` / `SUPPRESSED`), and broadcasts SSE events via `RealtimeStreamPort`.
- **Delivery Worker & Channels (`NotificationDeliveryExecutionService`)**:
  - `BoundedNotificationDeliveryScheduler` claims pending batches with `FOR UPDATE SKIP LOCKED` lease tokens and recovers expired `PROCESSING` leases.
  - Channel adapters: `InAppNotificationChannelAdapter`, `EmailNotificationChannelAdapter` (RFC 5321/5322 MIME multipart/alternative SMTP + STARTTLS + AUTH PLAIN), `SlackNotificationChannelAdapter`, and `WebhookNotificationChannelAdapter` (HMAC-SHA-256 `X-IncidentIQ-Signature`, `Redirect.NEVER`, strict `WebhookUrlValidator` SSRF checks).

## 2. Real-Time SSE Streaming (`SseNotificationBrokerAdapter`)
- Endpoint: `GET /api/v1/projects/{projectId}/events/stream` (`text/event-stream`).
- Auth uses `Authorization: Bearer <jwt>` headers via `fetch` `ReadableStream` on the client (zero JWT exposure in URLs).
- Enforces `ProjectPermission.VIEW_PROJECT`, per-user/per-project stream limits, periodic `: heartbeat` frames, dead-emitter cleanup, and periodic `ProjectAccessPort.findMemberRole` membership revalidation.

## 3. Operational Dashboard (`com.incidentiq.dashboard`)
- Strictly project-scoped CQRS aggregation under `/api/v1/projects/{projectId}/dashboard/{overview,incident-trends,log-volume,service-summary,response-metrics,ai-summary}` gated by `ProjectPermission.VIEW_DASHBOARD` and backed by bounded PostgreSQL `date_bin` rollups in `JdbcDashboardQueryAdapter`.
