# Standardized Event Contracts

## 1. Versioned `EventEnvelope<T>` Contract

Defined in [EventEnvelope.java](file:///C:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java) and serialized explicitly without Java type headers via [JacksonEventEnvelopeCodec.java](file:///C:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/messaging/infrastructure/kafka/serializer/JacksonEventEnvelopeCodec.java).

- **Maximum Serialized Envelope Size**: `65,536` bytes (`64 KiB`, configurable via `incidentiq.messaging.max-event-bytes`), comfortably below broker/producer `1 MiB` limits.
- **Bounded Message Truncation**: `payload.message` is bounded to `2,048` characters from already-sanitized ingestion output.
- **Identity Separation**: `eventId` (UUID generated per domain event) is strictly distinct from `payload.sourceEventId` (client idempotency key).

### `LOG_INGESTED` Schema Version `1` Example

```json
{
  "eventId": "9b4a4f68-50c8-4fd5-92d4-e294119079d3",
  "eventType": "LOG_INGESTED",
  "schemaVersion": 1,
  "source": "incidentiq.ingestion",
  "aggregateType": "LOG_EVENT",
  "aggregateId": "7d1a4c5e-2c45-4c88-9b7a-21f43a8844c1",
  "projectId": "11111111-1111-1111-1111-111111111111",
  "serviceId": "22222222-2222-2222-2222-222222222222",
  "environment": "PRODUCTION",
  "occurredAt": "2026-12-03T10:30:00Z",
  "publishedAt": "2026-12-03T10:30:01Z",
  "correlationId": "corr-1001",
  "causationId": null,
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "payload": {
    "logId": "7d1a4c5e-2c45-4c88-9b7a-21f43a8844c1",
    "sourceEventId": "payment-error-001",
    "level": "ERROR",
    "message": "Database connection timeout",
    "exceptionType": "java.sql.SQLTimeoutException",
    "occurredAt": "2026-12-03T10:30:00Z"
  }
}
```
