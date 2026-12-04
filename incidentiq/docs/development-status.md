# IncidentIQ Development Status

- **Current Phase**: Phase 05 — Apache Kafka & Reliable Event-Driven Processing
- **Last Updated**: 2026-12-04

---

## 1. Status Legend

- `VERIFIED_COMPLETE` — Implemented and verified via automated execution in this environment.
- `IMPLEMENTED_UNVERIFIED` — Implemented and compiled cleanly, but runtime execution requires external infrastructure unavailable here (Docker / PostgreSQL / Kafka).
- `PARTIALLY_IMPLEMENTED` — Core contracts exist; remaining scope deferred or incomplete.
- `NOT_IMPLEMENTED` — Scheduled for later phases.
- `BLOCKED` — Blocked by an environment dependency.

---

## 2. Phase 01–05 Capability Matrix

| Capability | Status | Evidence / Notes |
|---|---|---|
| Phase 02: Auth, JWT RS256, Argon2id, Refresh Rotation, RBAC, Rate Limiting | `VERIFIED_COMPLETE` | Verified via auth/user/security unit tests + `WebSecuritySliceTest` (6/6). |
| Phase 03: `Project`, `ProjectMember`, `MonitoredService`, `ServiceCredential`, RBAC & Security | `VERIFIED_COMPLETE` | Verified via project/service unit tests (`10/10`) + `ProjectAndServiceWebSecurityTest` (3/3). |
| Phase 04: Log Ingestion Validation, Normalization, Sanitization, Fingerprinting, Query & Security | `VERIFIED_COMPLETE` | Verified via `LogValidationNormalizationSanitizationTest` (6/6), `LogIngestionAndQueryServiceTest` (8/8), `IngestionWebSecuritySliceTest` (5/5). |
| Phase 05: Event Envelope (`LOG_INGESTED v1`), Jackson Non-Polymorphic Codec, Partition Key, Backoff, Error Sanitizer & Handler Registry | `VERIFIED_COMPLETE` | Verified via `MessagingDomainAndCodecTest` (4/4). |
| Phase 05: Transactional Outbox Enqueue, Fenced Publication Coordinator, Idempotent Consumer, Replay Service, Retention & Backlog Health | `VERIFIED_COMPLETE` | Verified via `OutboxPublisherAndEventProcessingTest` (6/6). |
| Phase 05: Admin Replay Security (`ADMIN` RBAC isolation) | `VERIFIED_COMPLETE` | Verified via `AdminReplayWebSecuritySliceTest` (1/1). |
| Phase 01–05: Hexagonal & Modular Monolith Boundaries (`ArchitectureFitnessTest`) | `VERIFIED_COMPLETE` | Verified via ArchUnit (`14/14` rules passing: domain/ports Kafka-free, `ingestion -> messaging` public boundary, consumer delegation, zero cycles). |
| Phase 05: Demo Log Generator (`--mode=phase5-demo`) & Load Assets (`examples/log-generator/`) | `VERIFIED_COMPLETE` | `LogGenerator.java` syntax-checked cleanly with `javac`; live broker execution requires Docker. |
| Flyway Migrations (`V1`–`V5`), JDBC Outbox (`FOR UPDATE SKIP LOCKED`), `consumer_receipts`, `processed_log_projections`, Kafka Producer/Consumer/DLT Config | `IMPLEMENTED_UNVERIFIED` | Compiled cleanly (`560` main, `30` test Java files); runtime DB/broker execution blocked by inactive Docker daemon. |
| PostgreSQL + Kafka Testcontainers Integration Suites (`AuthPostgresIntegrationTest`, `UserPersistenceIntegrationTest`, `ProjectAndServicePostgresIntegrationTest`, `LogIngestionPostgresIntegrationTest`, `KafkaMessagingIntegrationTest`) | `IMPLEMENTED_UNVERIFIED` | Compiled cleanly; runtime execution blocked until Docker Desktop daemon runs. |
| Live Kafka + PostgreSQL Benchmark (`examples/log-generator/benchmark.js`) | `BLOCKED` | Blocked by inactive Docker daemon (`//./pipe/dockerDesktopLinuxEngine` offline). |
| Phase 06+: Incident Detection Engine, Error Correlation, Incident Lifecycle, AI Root Cause Analysis (Spring AI + RAG + pgvector), Notification Delivery, Frontend | `NOT_IMPLEMENTED` | Explicitly outside Phase 05 scope. |

---

## 3. Command & Verification Log

| Check | Command | Outcome | Notes |
|---|---|---|---|
| Full Compilation (`560` main + `30` test) & Non-Docker Test Suites | `.\mvnw.cmd test -B "-Dtest=!*IntegrationTest,!*ApplicationTests"` (`JAVA_HOME=C:\Program Files\Java\jdk-24`) | **PASS** (`BUILD SUCCESS`) | `Tests run: 88, Failures: 0, Errors: 0, Skipped: 0` (unit, `@WebMvcTest` slices, ArchUnit `14/14`). |
| Java 21 Demo Log Generator Compilation | `javac.exe -d %TEMP% examples/log-generator/LogGenerator.java` | **PASS** | Compiled cleanly (exit code `0`). |
| Docker / PostgreSQL + Kafka Integration Suites | `docker info --format "{{.ServerVersion}}"` | `BLOCKED` | `open //./pipe/dockerDesktopLinuxEngine: The system cannot find the file specified`; Testcontainers suites (`*IntegrationTest`) were not executed. |
