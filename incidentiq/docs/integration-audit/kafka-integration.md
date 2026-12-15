# Kafka & Event-Driven Messaging Integration Verification

- **Modules Verified**: `messaging`, `ingestion`, `detection`, `incident`, `analysis`, `rag`, `notification`
- **Status**: `VERIFIED_CODE_AND_UNIT` (`MessagingDomainAndCodecTest`, `OutboxPublisherAndEventProcessingTest`, `AdminReplayWebSecuritySliceTest` pass; live `KafkaMessagingIntegrationTest` blocked offline).

---

## 1. Outbox -> Kafka -> Idempotent Consumer Pipeline

1. **Producer Safety (`KafkaEventPublisherAdapter.java`)**:
   - Enforces explicit topic allowlist (`config.allowedTopics()`), throwing `NonRetryableEventException("DISALLOWED_TOPIC")` on unknown topics.
   - Configured (`application.yml`) with `acks: all`, `enable-idempotence: true`, `retries: 5`, `max-in-flight-requests: 5`, `compression-type: lz4`, bounded `send-timeout: 5s`.
   - Injects `X-Event-Id`, `X-Event-Type`, `X-Schema-Version`, `X-Replay-Count`, `X-Correlation-Id`, `X-Trace-Id`, and W3C `traceparent` headers.
2. **Topic & Consumer Group Wiring Audit**:

| Topic (`application.yml`) | Producer Module(s) | Consumer Class | Consumer Group | Schema Version Check & Idempotency |
|---|---|---|---|---|
| `incidentiq.logs.ingested.v1` (+ `.DLT`) | `ingestion` | `KafkaLogIngestedConsumer`, `KafkaDetectionLogConsumer` | `incidentiq-log-processing-v1`, `incidentiq-incident-detection-v1` | `header.schemaVersion() == 1` + `consumer_receipts` `(consumer_group, event_id)` |
| `incidentiq.incidents.detected.v1` (+ `.DLT`) | `detection` | `KafkaIncidentDetectedConsumer` | `incidentiq-incident-management-v1` | `EventType.INCIDENT_DETECTED` + v1 + `consumer_receipts` |
| `incidentiq.incidents.created.v1` | `incident` | `KafkaIncidentCreatedAnalysisConsumer`, `KafkaNotificationConsumer` | `incidentiq-ai-analysis-v1`, `incidentiq-notification-events-v1` | v1 + `consumer_receipts` |
| `incidentiq.incidents.updated.v1` | `incident` | `KafkaHistoricalIncidentConsumer`, `KafkaNotificationConsumer` | `incidentiq-rag-historical-v1`, `incidentiq-notification-events-v1` | Filters resolved/reopened/merged & lifecycle updates + `consumer_receipts` |
| `incidentiq.analysis.requested.v1` (+ `.DLT`) | `analysis` | `KafkaAnalysisRequestedConsumer` | `incidentiq-ai-analysis-v1-worker` | v1 + `consumer_receipts` |
| `incidentiq.analysis.completed.v1` / `.failed.v1` | `analysis` | `KafkaNotificationConsumer` | `incidentiq-notification-events-v1` | v1 + `consumer_receipts` |
| `incidentiq.knowledge.indexing.requested.v1` (+ `.DLT`) | `rag` | `KafkaKnowledgeIndexingConsumer` | `incidentiq-knowledge-indexing-v1` | v1 + `consumer_receipts` |
| `incidentiq.knowledge.indexing.completed.v1` / `.failed.v1` | `rag` | `KafkaNotificationConsumer` | `incidentiq-notification-events-v1` | v1 + `consumer_receipts` |

3. **Retry, Lease Recovery & Retention (`OutboxPublishCoordinator.java`, `OutboxAndReceiptRetentionService.java`)**:
   - Exponential backoff + jitter via `BackoffCalculator`; permanent serialization/size/topic failures transition immediately to `FAILED` without retry storms.
   - Expired lease claims (`recoverExpiredClaims`) automatically recover workers crashed mid-send.
   - Bounded cleanup (`MAX_BATCHES_PER_RUN = 100`) purges only `PUBLISHED` events older than `7d` and receipts older than `30d`, preserving `PENDING`/`FAILED` events for operator replay (`POST /api/v1/admin/messaging/replay/{outboxEventId}`).

---

## 2. Guarantees & Honest Limitations

- **Verified Guarantee**: **At-least-once delivery with idempotent consumer deduplication** inside PostgreSQL (not global end-to-end distributed XA transactions).
- **Verified Blocker**: Live broker disconnect, partition rebalance, and DLT routing integration tests (`KafkaMessagingIntegrationTest`) could not run without Docker Desktop.
