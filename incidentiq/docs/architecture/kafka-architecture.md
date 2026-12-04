# Kafka Architecture & Security Model

## 1. Local Broker Topology (`compose.yml`)

- Single-broker **Apache Kafka 3.8.1 in KRaft mode** (`KAFKA_PROCESS_ROLES: broker,controller`, no ZooKeeper).
- Dual listeners:
  - `PLAINTEXT_HOST://localhost:9092` (bound strictly to `127.0.0.1` for host Spring Boot runs & Testcontainers/CLI).
  - `PLAINTEXT_INTERNAL://kafka:29092` (container-to-container Docker network communication, e.g. optional `kafka-ui` profile).
- `KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"` — topics are explicitly declared by [MessagingTopicConfig.java](file:///C:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/messaging/infrastructure/kafka/topic/MessagingTopicConfig.java) in local/test environments.

> [!WARNING]
> **Single-Broker Limitation**: The local Docker KRaft broker (`replication-factor=1`) provides zero fault tolerance or high availability. Production clusters must run `>= 3` brokers with `replication.factor=3`, `min.insync.replicas=2`, TLS encryption, SASL authentication, and per-service Kafka ACLs.

## 2. Producer Configuration

```mermaid
sequenceDiagram
    participant Pub as OutboxPublishCoordinator
    participant KPub as KafkaEventPublisherAdapter
    participant Broker as Kafka Broker (acks=all)

    Pub->>KPub: publish(topic, partitionKey, envelopeJson)
    KPub->>KPub: Verify topic allowlist + attach X-* headers
    KPub->>Broker: kafkaTemplate.send(...).get(sendTimeout)
    Broker-->>KPub: RecordMetadata (partition, offset)
    KPub-->>Pub: PublishResult
    Pub->>Pub: Short TX: markPublished(id, claimToken)
```

Configured in [MessagingKafkaConfig.java](file:///C:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java): `acks=all`, `enable.idempotence=true`, `max.in.flight.requests.per.connection=5`, bounded `request.timeout.ms` / `delivery.timeout.ms` / `sendTimeout`, `compression.type=lz4`, explicit `StringSerializer` / `StringDeserializer` (zero polymorphic Java serialization), and Micrometer producer/consumer listeners.

## 3. Consumer Architecture & Concurrency

- `incidentIqKafkaListenerContainerFactory` sets `AckMode.MANUAL_IMMEDIATE`, `enable.auto.commit=false`, `isolation.level=read_committed`, bounded `max.poll.records=50`, `max.poll.interval.ms=5m`, `concurrency=3` matching the 3 partitions of `incidentiq.logs.ingested.v1`, and a `15s` container shutdown timeout.
- **Security**: Kafka stays internal-only; clients only enter through authenticated REST endpoints (`/api/v1/logs/ingest/**`). All serialized envelopes originate from validated & sanitized domain models.
