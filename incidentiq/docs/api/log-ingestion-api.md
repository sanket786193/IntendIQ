# Log Ingestion API Reference

Machine-to-machine endpoints authenticated exclusively via `X-IncidentIQ-API-Key`.
Human JWTs sent to these endpoints return `401 Unauthorized`.

---

## 1. Ingest Single Log Event

- **Endpoint**: `POST /api/v1/logs/ingest`
- **Headers**:
  - `X-IncidentIQ-API-Key: <raw-service-api-key>`
  - `Content-Type: application/json`

### Request Body

```json
{
  "eventId": "ord-evt-10042",
  "level": "ERROR",
  "message": "PostgreSQL connection timeout waiting for HikariPool-1",
  "loggerName": "com.orders.OrderRepository",
  "threadName": "http-nio-8080-exec-4",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "spanId": "00f067aa0ba902b7",
  "correlationId": "corr-checkout-42",
  "exceptionType": "java.sql.SQLTransientConnectionException",
  "stackTrace": "at com.orders.OrderRepository.save(OrderRepository.java:88)",
  "serviceVersion": "2.4.1",
  "occurredAt": "2026-12-01T12:00:00Z",
  "attributes": {
    "httpStatus": 503,
    "timeoutMs": 3000
  }
}
```

### Responses

- `201 Created`: Newly persisted event:
  ```json
  {
    "eventId": "ord-evt-10042",
    "logId": "7d1a4c5e-2c45-4c88-9b7a-21f43a8844c1",
    "status": "INGESTED",
    "ingestedAt": "2026-12-01T12:00:01.104Z"
  }
  ```
- `200 OK`: Exact idempotent retry (`status`: `"DUPLICATE"`, returns existing `logId` and `ingestedAt`).
- `400 Bad Request`: Validation error (RFC 9457 `ProblemDetail`).
- `401 Unauthorized`: Missing, invalid, revoked, or expired API key, or disabled/archived service/project.
- `409 Conflict`: Reused `eventId` with different normalized/sanitized content.
- `413 Payload Too Large`: HTTP body exceeds `2 MiB` (`max-payload-bytes`).
- `429 Too Many Requests`: Rate limit / concurrency cap exceeded (includes `Retry-After` header).

---

## 2. Ingest Log Batch (Partial Acceptance)

- **Endpoint**: `POST /api/v1/logs/ingest/batch`
- **Limits**: `1..500` events per request, total HTTP body `<= 2 MiB`.

### Request Body

```json
{
  "batchId": "shipper-batch-20261201-01",
  "logs": [
    {
      "eventId": "evt-001",
      "level": "INFO",
      "message": "Checkout request completed",
      "occurredAt": "2026-12-01T12:00:00Z"
    }
  ]
}
```

### Responses

- `200 OK`: Processed batch summary (valid items persisted even if some items are invalid or conflicting):
  ```json
  {
    "batchId": "shipper-batch-20261201-01",
    "received": 3,
    "inserted": 1,
    "duplicates": 1,
    "rejected": 1,
    "errors": [
      {
        "index": 2,
        "eventId": "evt-bad",
        "code": "INVALID_LOG_LEVEL",
        "message": "Unsupported log level: TRACE_DEBUG"
      }
    ]
  }
  ```
- `400 Bad Request`: Empty batch (`0` events) or batch size exceeding `500`.
- `401 / 413 / 429`: Same guards as single ingestion.
