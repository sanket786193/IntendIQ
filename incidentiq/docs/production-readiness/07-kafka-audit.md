# 07 — Kafka & Event-Driven Processing Audit

- **Audit Date**: 2026-12-10
- **Live Kafka Broker Status**: **`BLOCKED`** locally (`dockerDesktopLinuxEngine` offline). Verified via unit/service tests (`MessagingDomainAndCodecTest`, `OutboxPublisherAndEventProcessingTest`, `AdminReplayWebSecuritySliceTest`).

---

## Architecture & Guarantees Audited

- **Delivery Semantics**: **At-least-once** outbox publication + **Idempotent Consumer** (`consumer_receipts` unique constraint committed inside the business transaction in `EventProcessingService`). Never falsely claims distributed two-phase commit or end-to-end exactly-once across external side effects.
- **Topic Configuration**: Externalized in `application.yml` (`incidentiq.logs.ingested`, `incidents.detected`, `incidents.created`, `incidents.updated`, `analysis.*`, `knowledge.*`, `notifications.*` plus matching `.dlt` dead-letter topics with `14d` retention). Partition keys isolate per-project/entity causal order.
- **Outbox Durability & Outage Behavior**: Domain modules enqueue `outbox_events` inside their ACID commit. During Kafka downtime, `LogIngestionService` preserves committed logs and pending outbox rows; `OutboxPublishCoordinator` applies exponential backoff with jitter (`BackoffCalculator`); above `5,000`/`15,000` backlog hysteresis thresholds, `ApiRateLimitAndBackpressureFilter` returns `429`/`503` + `Retry-After`.
- **Serialization & Poison Messages**: `JacksonEventEnvelopeCodec` (non-polymorphic Jackson 3) + `EventEnvelopeValidator` (`maxEventBytes`) + `KafkaDeadLetterRecoverer` route poison payloads cleanly to `.dlt`; `AdminEventReplayController` (`ROLE_ADMIN`) enables controlled replay.
- **Blocked Verifications**: Live broker restart recovery, consumer group rebalance, and live `.dlt` routing (`KafkaMessagingIntegrationTest`) require Docker.
