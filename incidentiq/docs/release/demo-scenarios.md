# IncidentIQ Demo Simulation Scenarios

| Scenario | Service | Signal & Rule Matched | Generated Synthetic Telemetry |
|---|---|---|---|
| **Scenario A (`DB_EXHAUSTION`)** | `Payment Service` | `CRITICAL` (`ERROR_COUNT >= 3 in 60s`) | `5` logs (`HikariPool-1 - Connection is not available, request timed out after 30000ms`, `SQLTransientConnectionException`, HTTP `500`, `30012ms`) |
| **Scenario B (`PAYMENT_HTTP_500`)** | `Order Service` | `HIGH` (`ERROR_RATE > 20% in 60s`) | `5` logs (`Upstream payment settlement gateway returned HTTP 502/500`, `GatewayTimeoutException`, HTTP `502`, `4820ms`) |
| **Scenario C (`REDIS_UNAVAILABILITY`)** | `Inventory Service` | `HIGH` (`LATENCY_THRESHOLD > 1000ms`) | `5` logs (`Redis command timed out after 1500ms; falling back to primary PostgreSQL`, `RedisCommandTimeoutException`, `1540ms`) |
| **Scenario D (`CRITICAL_FATAL_FAILURE`)** | `Authentication Service` | `CRITICAL` (`CRITICAL_EVENT == FATAL`) | `3` `FATAL` logs (`JWKS RSA signing key rotation verification failed`, `SignatureException`, HTTP `500`) |

All scenarios generate a `7`-stage pipeline execution trace (`Synthetic Log Generator` -> `Auth & Normalization` -> `Outbox Persistence` -> `Kafka Dispatch` -> `Sliding-Window Evaluation` -> `Incident Created` -> `Safe In-App Notification`) and feed directly into the 11-step skip/resume Guided Walkthrough.
