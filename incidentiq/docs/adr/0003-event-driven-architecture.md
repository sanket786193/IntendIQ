# ADR-0003: Adopt Event-Driven Architecture with Planned Kafka & Transactional Outbox

- **Status**: Accepted (Scaffolded; Implementation Planned)
- **Date**: 2026-12-03

## Context

When logs are ingested and incidents are created or resolved, multiple downstream side effects must occur: detection rule evaluation, AI root cause analysis, Slack/Email/WebSocket alerting, RAG historical indexing, and audit logging. Calling every downstream module synchronously creates tight coupling, cascades latency/failures (especially for slow LLM calls), and introduces circular dependency risks.

## Decision

Adopt an **Event-Driven Architecture** for cross-module workflows:

1. Modules raise pure `domain.event` records for state transitions.
2. Shared `messaging` infrastructure (`com.incidentiq.messaging`) will provide **Apache Kafka** integration and a **Transactional Outbox** pattern so database mutations and outbound events are committed atomically in PostgreSQL before broker publication.
3. Consumers (`detection`, `incident`, `analysis`, `rag`, `notification`, `audit`) subscribe via `infrastructure.messaging` inbound adapters and delegate to `application.port.in`.

## Consequences

- **Positive**: Decouples incident creation from slow AI inference and external notification channels, improves fault isolation and replayability, and prevents cyclic module dependencies.
- **Trade-offs**: Introduces eventual consistency across modules and requires idempotent event consumers, dead-letter handling, and outbox relay monitoring in later phases.
- **Phasing**: Kafka dependencies, broker containers, and outbox tables are intentionally deferred until Phase 1 scaffolding and core domain persistence are complete.
