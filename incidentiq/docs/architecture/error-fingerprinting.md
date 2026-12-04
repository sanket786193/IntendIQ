# Error Fingerprinting & Incident Correlation

## 1. Fingerprinting Algorithm (`v1`)

Implemented in [ErrorFingerprintGenerator.java](file:///C:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java):
1. Accepts already-sanitized log message, `exceptionType`, `loggerName`, and `topStackFrame`.
2. Replaces UUIDs (`<uuid>`), ISO-8601 timestamps (`<timestamp>`), IPv4 addresses (`<ip>`), long hex tokens (`<hex>`), and standalone digits (`<number>`) while keeping error wording and class/frame identifiers intact to avoid false over-normalization collisions.
3. Computes deterministic lowercase hex SHA-256 over `"v1|<projectId>|<serviceId>|<environment>|<exceptionType>|<loggerName>|<topStackFrame>|<normalizedTemplate>"`.

## 2. Identity Separation

| Identifier | Scope | Purpose |
|---|---|---|
| Log `eventId` | Ingestion (`(service_id, event_id)`) | HTTP retry deduplication & conflict detection |
| Kafka `eventId` | Messaging (`(consumer_name, event_id)`) | Idempotent Kafka delivery deduplication |
| `IncidentFingerprint` | Detection rule & group (`fingerprint_version=1`) | Correlating related errors into one group |
| `episodeId` | Active/Recovered episode | Distinct occurrence of threshold violation |

## 3. Grouping Strategies

- `SERVICE`: Correlates all qualifying signals per service+environment.
- `ERROR_FINGERPRINT`: Groups by exception + stack frame + normalized message template within project/service/environment.
- `TRACE_ID`: Groups by W3C `traceId` within project/service/environment, falling back cleanly to `ERROR_FINGERPRINT` when `traceId` is absent. Never correlates across projects or environments.
