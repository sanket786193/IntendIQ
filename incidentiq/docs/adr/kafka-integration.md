# ADR: Apache Kafka Integration Without Schema Registry or Kafka Streams

## Status
Accepted (Phase 05)

## Context
IncidentIQ needs reliable asynchronous event propagation between synchronous ingestion and upcoming incident detection / AI analysis modules while preserving modular monolith simplicity.

## Decision
- Integrate `spring-boot-starter-kafka` (`4.2.0` / Apache Kafka `4.4.0` clients) backed by a KRaft-mode broker in `compose.yml` (`apache/kafka:3.8.1`).
- Use explicit `StringSerializer` / `StringDeserializer` with non-polymorphic Jackson 3 `EventEnvelope<T>` mapping instead of Confluent Schema Registry or Kafka Streams in Phase 05.
- Isolate Kafka listener/producer mechanics inside `com.incidentiq.messaging.infrastructure.kafka`, enforcing via ArchUnit that domain & port packages never import Kafka classes.

## Consequences
- Minimal operational overhead (no ZooKeeper, no Schema Registry, no separate microservices).
- Safe from Jackson `@class` polymorphic deserialization vulnerabilities.
- Future phases can register separate consumer groups on `incidentiq.logs.ingested.v1` cleanly.
