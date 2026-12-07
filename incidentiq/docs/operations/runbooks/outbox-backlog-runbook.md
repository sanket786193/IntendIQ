# Runbook: Transactional Outbox Backlog Growth

## Detection Signals
- Alert: `IncidentIqOutboxBacklogHigh` (`incidentiq_outbox_pending > 5000`)
- Health endpoint: `outboxBacklog.details.messagingState = DEGRADED`

## Root Causes & Mitigation
1. **Kafka Broker Slow/Down**: inspect `docker compose ps kafka` and broker logs; outbox accumulates safely in PostgreSQL while ingestion continues accepting committed log batches.
2. **Stale Worker Leases**: verify `OutboxPublishCoordinator.recoverExpiredClaims()` is running and `incidentiq.messaging.outbox.claim-duration` matches broker timeouts.
3. **Worker Concurrency**: adjust `incidentiq.messaging.outbox.batch-size` and `max-concurrent-sends` carefully without saturating `DB_POOL_MAX_SIZE`.
4. Monitor `incidentiq_outbox_published_total` and `incidentiq_outbox_publish_failures_total` until backlog drains.
