# Log Processing Pipeline

Each incoming single or batch log entry flows through a deterministic 6-stage pipeline managed by `LogIngestionService` and `LogEventFactory`:

```mermaid
flowchart LR
    A["1. Payload Size Guard<br/>(2 MiB HTTP Filter)"] --> B["2. Rate Limit Check<br/>(per serviceId)"]
    B --> C["3. Validation Chain<br/>(7 ordered validators)"]
    C --> D["4. Normalization<br/>(trim, enums, reserved strip)"]
    D --> E["5. ReDoS-Safe Sanitization<br/>(secrets, JWT, URI, Luhn PAN)"]
    E --> F["6. SHA-256 Fingerprint &<br/>JDBC ON CONFLICT Insert"]
```

## Stage Details

1. **Payload Size Guard (`IngestionPayloadSizeFilter`)**:
   - Rejects HTTP requests exceeding `incidentiq.ingestion.max-payload-bytes` (`2097152` = 2 MiB default) via `Content-Length` header check and bounded `ServletInputStream` byte counting *before* Jackson deserializes the body.
2. **Service Rate Limiter (`InMemoryIngestionRateLimiter`)**:
   - Enforces concurrency permits (`maxConcurrentRequests`), `requestsPerMinute`, and `eventsPerMinute` strictly scoped by authenticated `serviceId` (rotating credentials does not bypass quotas).
3. **Validation Chain (`LogValidationChain`)**:
   - `EventIdValidator` -> `LogLevelValidator` -> `MessageValidator` -> `TimestampValidator` -> `TraceContextValidator` -> `StackTraceValidator` -> `AttributesValidator`.
   - Enforces future skew (`<= 5m`), past age (`<= 90d`), W3C trace/span hex lengths (32 / 16 hex chars), stack trace max length (32 KiB), and attribute depth (`<= 5`), key count (`<= 50`), finite numbers (rejects `NaN`/`Infinity`), and JSON payload byte budget (`<= 16 KiB`).
4. **Normalization (`LogNormalizer`)**:
   - Preserves original log message capitalization, normalizes `level` (`WARNING -> WARN`), trims identifiers, lowercases `traceId`/`spanId`, parses ISO-8601 `occurredAt` to UTC `Instant`, and strips reserved attributes (`id`, `eventId`, `projectId`, `serviceId`, `environment`, `ingestedAt`).
5. **Sanitization (`LogSanitizer` & `LogSanitizationPolicy`)**:
   - Redacts sensitive attribute keys (recursively traversing nested maps and lists) and applies linear-time bounded regex patterns on message, stack trace, and string attribute values:
     - Private key PEM blocks (`-----BEGIN ... PRIVATE KEY-----`)
     - Embedded URI userinfo passwords (`protocol://user:pass@host`)
     - IncidentIQ API keys (`iiq_*`)
     - `Bearer <token>` headers and JWT strings (`eyJ...`)
     - Sensitive `key=value` / `key:value` assignments
     - Luhn-verified 13–19 digit payment card sequences
6. **Fingerprinting & Persistence (`LogContentFingerprinter` & `JdbcLogEventRepositoryAdapter`)**:
   - Computes deterministic SHA-256 over `serviceId`, `eventId`, normalized/sanitized payload fields, and sorted attribute maps.
   - Multi-row parameterized JDBC `INSERT ... ON CONFLICT (service_id, event_id) DO NOTHING RETURNING event_id` inserts in configured chunks (`batch-size`), then checks persisted `content_fingerprint` for any uninserted `eventId` to distinguish idempotent `DUPLICATE` from conflicting reuse (`CONFLICT`).
