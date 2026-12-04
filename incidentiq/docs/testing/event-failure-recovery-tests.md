# Failure Recovery Test Matrix (Phase 05)

| Scenario | Description | Covered By |
|---|---|---|
| **A — Successful Ingestion** | Log + outbox commit atomically -> Kafka publish -> consumer receipt + projection + manual offset ack | `OutboxPublisherAndEventProcessingTest`, `KafkaMessagingIntegrationTest` |
| **B — Database Insertion Failure** | Mid-TX error rolls back both `log_events` & `outbox_events`; nothing reaches Kafka | `KafkaMessagingIntegrationTest` |
| **C — Kafka Unavailable** | Disabled/unreachable Kafka lets ingestion succeed cleanly; outbox keeps `PENDING` rows for recovery | `DisabledEventPublisherAdapter`, `OutboxBacklogHealthIndicator` |
| **D — Publisher Crash** | Expired `claim_token` leases recovered by `recoverExpiredClaims`; stale claim updates fenced (`markPublished == false`) | `OutboxPublisherAndEventProcessingTest` |
| **E — Consumer Crash Before Offset Ack** | Redelivered Kafka record hits `consumer_receipts` (`ON CONFLICT DO NOTHING`), skips projection, commits offset | `OutboxPublisherAndEventProcessingTest`, `KafkaMessagingIntegrationTest` |
| **F — Permanent Failure -> DLT** | Malformed JSON / unsupported schema skips retries -> sanitized DLT wrapper on same partition | `OutboxPublisherAndEventProcessingTest`, `KafkaMessagingIntegrationTest` |
| **G — DLT Publication Failure** | DLT send failure throws `DeadLetterPublicationException` without acknowledging source offset | `OutboxPublisherAndEventProcessingTest` |
| **H — Concurrent Publishers** | `FOR UPDATE SKIP LOCKED` + per-batch `claimToken` prevent duplicate claims and stale state overwrites | `JdbcOutboxRepositoryAdapter`, `OutboxPublisherAndEventProcessingTest` |
