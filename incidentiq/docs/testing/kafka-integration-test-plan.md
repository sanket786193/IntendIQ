# Kafka & Event-Driven Integration Test Plan

## 1. Automated Suites

| Suite | Scope | Requirements |
|---|---|---|
| [MessagingDomainAndCodecTest.java](file:///C:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/messaging/MessagingDomainAndCodecTest.java) | Envelope creation, bounds, JSON codec, partition key, state transitions, exponential backoff, sanitizer, handler registry | Pure JVM (Unit) |
| [OutboxPublisherAndEventProcessingTest.java](file:///C:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/messaging/OutboxPublisherAndEventProcessingTest.java) | Enqueue, publisher acks/retries/fencing, consumer idempotency, replay checks, retention, health indicator, DLT sanitization/failure propagation | Mockito + `SimpleMeterRegistry` + fixed `Clock` |
| [AdminReplayWebSecuritySliceTest.java](file:///C:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/messaging/AdminReplayWebSecuritySliceTest.java) | Unauthenticated `401`, API-key `401`, human `USER` `403`, human `ADMIN` `200` on replay endpoint | `@WebMvcTest` |
| [ArchitectureFitnessTest.java](file:///C:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java) | Domain & port Kafka independence, consumer delegation, cross-module boundaries, acyclic slices | ArchUnit |
| [KafkaMessagingIntegrationTest.java](file:///C:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java) | End-to-end HTTP -> PostgreSQL -> Outbox -> Testcontainers Kafka KRaft -> Consumer -> Projection, DLT, duplicates, rollback, admin replay | Docker daemon (`postgres:16-alpine` + `apache/kafka:3.8.1`) |
