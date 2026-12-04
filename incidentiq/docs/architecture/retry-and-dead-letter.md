# Retry & Dead Letter Handling Architecture

## 1. Separating Publication Retries from Consumer Retries

| Failure Domain | Mechanism | Backoff Policy | Terminal Sink |
|---|---|---|---|
| Outbox -> Kafka publish | [OutboxPublishCoordinator.java](file:///C:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java) | Exponential + `[0.85, 1.15]` jitter (`1s` -> `5m`, max 10 attempts) | `outbox_events.status = FAILED` |
| Consumer processing | Spring Kafka `DefaultErrorHandler` + `ExponentialBackOffWithMaxRetries` | Exponential (`1s` x `2.0`, max `30s`, max 3 retries) | `incidentiq.logs.ingested.v1.DLT` |

## 2. Retryable vs Non-Retryable Classification

- **Retryable**: Database connectivity issues, connection pool timeouts, transient infrastructure errors.
- **Non-Retryable (`NonRetryableEventException`)**: Malformed JSON (`InvalidEventEnvelopeException`), missing required UUIDs/timestamps, oversized envelope bytes, unsupported `eventType` or `schemaVersion` (`UnsupportedEventSchemaException`). Non-retryable exceptions bypass retries and route directly to the DLT.

## 3. Safe Dead Letter Topic Recovery (`KafkaDeadLetterRecoverer`)

```mermaid
flowchart TD
    Fail["Record Exhausts Retries or Non-Retryable"] --> Classify["Classify Error & Sanitize Message"]
    Classify --> Trust{"Valid Sanitized Envelope?"}
    Trust -->|"Yes (e.g. DB exhausted retries)"| Keep["Wrap validated payload + diagnostic headers"]
    Trust -->|"No (corrupt/untrusted JSON)"| Strip["Omit raw payload ([UNTRUSTED_OR_INVALID_PAYLOAD_OMITTED])"]
    Keep --> SendDLT["Sync send to <topic>.DLT (same partition) .get(timeout)"]
    Strip --> SendDLT
    SendDLT -->|"Broker Ack OK"| Ack["Commit original offset & increment DLT metric"]
    SendDLT -->|"DLT Send Fails"| Throw["Throw DeadLetterPublicationException -> Do NOT commit offset"]
```

> [!IMPORTANT]
> **Partition Blocking Trade-off**: Keeping consumer retries in-partition avoids extra retry topics in Phase 05 at the cost of briefly pausing subsequent events on that single partition during transient retries (`<= 3` short backoffs). If DLT publication itself fails, the original offset is **never** committed so data is never silently lost.
