# Log Query & Retrieval API Reference

Human-facing endpoints authenticated via `Authorization: Bearer <accessToken>`.
Requires project membership with `VIEW_SERVICES` permission (`VIEWER`, `RESPONDER`, `MAINTAINER`, `OWNER`).

---

## 1. Search Project Logs

- **Endpoint**: `GET /api/v1/projects/{projectId}/logs`
- **Query Parameters** (all optional):
  - `serviceId` (UUID — must belong to `projectId`, otherwise `404`)
  - `level` (`TRACE | DEBUG | INFO | WARN | ERROR | FATAL`, also accepts `WARNING`)
  - `environment` (`DEVELOPMENT | STAGING | PRODUCTION`, etc.)
  - `startTime` (ISO-8601 instant, inclusive lower bound on `occurredAt`)
  - `endTime` (ISO-8601 instant, inclusive upper bound on `occurredAt`)
  - `traceId` (32-hex string)
  - `correlationId`
  - `messageKeyword` (case-insensitive substring match; requires `endTime - startTime <= 7 days`, defaults to last 7 days when omitted)
  - `cursor` (opaque keyset pagination cursor from previous `nextCursor`)
  - `limit` (default `50`, capped at `200`)

### Response (`200 OK`)

```json
{
  "items": [
    {
      "id": "7d1a4c5e-2c45-4c88-9b7a-21f43a8844c1",
      "eventId": "ord-evt-10042",
      "serviceId": "22222222-2222-2222-2222-222222222222",
      "serviceName": "Order Service",
      "environment": "PRODUCTION",
      "level": "ERROR",
      "message": "PostgreSQL connection timeout waiting for HikariPool-1",
      "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
      "correlationId": "corr-checkout-42",
      "exceptionType": "java.sql.SQLTransientConnectionException",
      "occurredAt": "2026-12-01T12:00:00Z",
      "ingestedAt": "2026-12-01T12:00:01.104Z"
    }
  ],
  "nextCursor": "MjAyNi0xMi0wMVQxMjowMDowMFp8N2QxYTRjNWUtMmM0NS00Yzg4LTliN2EtMjFmNDNhODg0NGMx",
  "hasMore": true
}
```

---

## 2. Get Single Log Event Detail

- **Endpoint**: `GET /api/v1/projects/{projectId}/logs/{logId}`
- **Response (`200 OK`)**: Full log detail including `loggerName`, `threadName`, `spanId`, `stackTrace`, `serviceVersion`, and sanitized `attributes` JSON object.
- **Errors**: `404 Not Found` if user is not a project member (concealed IDOR) or `logId` does not exist in `projectId`.

---

## 3. Search Service Logs

- **Endpoint**: `GET /api/v1/projects/{projectId}/services/{serviceId}/logs`
- Convenience alias scoping `serviceId` from path while supporting all query filters (`level`, `environment`, `startTime`, `endTime`, `traceId`, `correlationId`, `messageKeyword`, `cursor`, `limit`).
