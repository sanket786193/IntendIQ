# IncidentIQ — Spoken Project Explanations & Interview Talking Points

All talking points below reflect only features, trade-offs, and behaviors verified in the IncidentIQ repository.

---

## 1. 30-Second Elevator Pitch

> "IncidentIQ is a production incident management platform I built with Java 21, Spring Boot, Kafka, PostgreSQL with pgvector, Redis, and React. Services stream logs via API keys into an idempotent ingestion pipeline backed by PostgreSQL and a Transactional Outbox to Kafka. A detection engine evaluates sliding windows to open correlated incidents, notifies responders over SSE, and runs bounded AI root-cause investigations grounded by hybrid pgvector RAG over runbooks and past incidents—with strict validation rejecting fabricated citations."

---

## 2. 60-Second Recruiter Explanation

> "IncidentIQ is my flagship Java backend portfolio project modeling the full lifecycle of production incidents—from log ingestion to detection, responder collaboration, AI-assisted root cause analysis, and postmortem knowledge indexing.
>
> I structured the backend as a Modular Monolith following Hexagonal Architecture, enforced by 35 ArchUnit tests, using Java 21, Spring Boot, PostgreSQL with Flyway and pgvector, Apache Kafka, Redis, Spring AI, and a React TypeScript frontend.
>
> Key reliability engineering problems I solved include guaranteeing zero log loss between PostgreSQL commits and Kafka using the Transactional Outbox pattern with `FOR UPDATE SKIP LOCKED`, making consumers idempotent, protecting multi-tenant project boundaries with RBAC and project-scoped Redis keys, and preventing AI hallucinations by validating every LLM evidence citation against persisted logs and knowledge chunks."

---

## 3. 3-Minute Technical Explanation

1. **Architecture & Boundaries (0:00–0:45)**:
   - Built as a **Hexagonal Modular Monolith** with 13 cohesive feature modules (`auth`, `user`, `project`, `service`, `audit`, `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, `dashboard`) plus cross-cutting `security`, `reliability`, `monitoring`, `common`, `config`.
   - Domain packages have zero Spring/SQL dependencies; inbound HTTP/Kafka adapters talk only to `application.port.in`, and outbound JDBC/Redis/AI/HTTP adapters implement `application.port.out`. Thirty-five ArchUnit tests enforce cycle freedom and dependency rules at build time.
2. **Ingestion to Detection Pipeline (0:45–1:45)**:
   - Monitored services authenticate with HMAC-SHA256-hashed `X-IncidentIQ-API-Key` headers (never stored in plaintext) and pass a Redis Lua token-bucket rate limiter plus outbox-backlog backpressure checks.
   - `LogIngestionService` normalizes, redacts secrets, computes a SHA-256 deduplication key, and atomically writes `log_events` + `outbox_events` inside one `@Transactional` database transaction.
   - `OutboxPublishCoordinator` claims rows using `FOR UPDATE SKIP LOCKED` with lease expiration and publishes JSON `EventEnvelope` payloads to partitioned Kafka topics (`incidentiq.logs.ingested`, etc.).
   - Consumers check `consumer_receipts` before running sliding-window (`ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, `CRITICAL_EVENT`) evaluations via `DetectionEngineService`, deduplicating candidates into correlated incidents.
3. **AI Investigation & Hybrid RAG (1:45–2:30)**:
   - Incident creation or user action queues a persistent `investigation_jobs` record. Workers acquire lease locks inside `TransactionTemplate` so crashed workers are recoverable via `recoverExpiredLeases`.
   - Before prompting `OpenAiProviderAdapter` or `OllamaProviderAdapter`, `ContextSanitizer` / `LogSanitizer` scrub PII/secrets and `RagHistoricalContextAdapter` retrieves past resolutions using **pgvector cosine similarity + PostgreSQL `tsvector` full-text search merged via Reciprocal Rank Fusion (RRF)**.
   - LLM tool access (`IncidentInvestigationTools`) is project-scoped, read-only, and hard-capped (`maxCalls`). Nine-stage `AiResponseValidator` verifies every cited log/chunk ID exists in PostgreSQL before persisting `incident_analyses`.
4. **Resilience, Security & Frontend (2:30–3:00)**:
   - Redis failure triggers controlled fallback to PostgreSQL/in-memory buckets instead of downtime; Kafka outages queue safely in the outbox.
   - A React/TypeScript SPA consumes JWT-authenticated REST APIs and live SSE streams (`/api/v1/projects/{projectId}/events/stream`) without proxy buffering.

---

## 4. 5-Minute Walkthrough & Architecture Interview Script

- **Minute 1 — Problem & Core Domain**: Why existing log viewers lack end-to-end correlation from noisy error bursts → deduplicated incident → grounded RCA hypothesis → searchable organizational memory. Walk through `projects` → `monitored_services` → `service_credentials` multi-tenant isolation model.
- **Minute 2 — Write Path Reliability**: Walk through `LogIngestionController` → `LogIngestionService` → `outbox_events` (`V4`/`V5`) → `KafkaEventPublisherAdapter` → `KafkaDetectionLogConsumer` (`consumer_receipts` + retry/DLT). Contrast transactional outbox vs. dual writes.
- **Minute 3 — Stateful Detection & Incident Lifecycle**: Explain `DetectionEngineService` sliding window observations (`detection_observations`), clean-window reset (`DetectionRecoveryService` intentionally does *not* auto-resolve human incidents), and `IncidentLifecycleService` state transitions + `version` optimistic locking + MTTR response cycles.
- **Minute 4 — Persistent Async AI & RAG**: Walk through `investigation_jobs` lease-based workers (`InvestigationExecutionService`), why LLM/embedding calls happen outside DB locks while lease recovery/claims run inside explicit `TransactionTemplate` transactions (a subtle P0 bug we found and fixed in Phase 12!), pgvector HNSW/cosine + `tsvector` RRF fusion, and 9-stage `AiResponseValidator`.
- **Minute 5 — Guardrails, Testing & Limitations**: Highlight RS256 JWT + refresh family reuse detection, SSRF-validated webhook delivery (`WebhookUrlValidator`), fail-fast `ProductionConfigurationValidator`, ArchUnit enforcement, Vite + Vitest frontend, and transparently mention what is tested in unit/slice tests vs. Docker Testcontainers ITs.

---

## 5. Deep-Dive Q&A Prompts

### Biggest Technical Challenge
Keeping asynchronous, multi-stage pipelines consistent without holding database transactions across external network calls (Kafka, OpenAI/Ollama, webhooks). Solving this required explicit `TransactionTemplate` boundaries for lease acquisition (`FOR UPDATE SKIP LOCKED`) and lease expiry recovery, performing external HTTP/AI I/O outside transaction bounds, and validating state/leases on commit.

### Most Important Design Decision
Choosing a **Hexagonal Modular Monolith** instead of premature microservices. It preserves single-transaction ACID outbox guarantees across modules, enables zero-network compile-time interface contracts enforced by ArchUnit, keeps local/CI debugging cohesive, and still leaves explicit Kafka `EventEnvelope` seams if any bounded context (such as `ingestion` or `analysis`) ever needed extraction.

### Failure Recovery Story
- **Kafka down**: Accepted logs remain durably committed in `log_events` and `outbox_events` (`PENDING`), backlog thresholds trigger `429`/`503` backpressure on ingress if needed, and polling resumes automatically when Kafka recovers.
- **Redis down**: `RedisCacheAsideAdapter` catches Redis exceptions, increments `incidentiq.cache.fallback` telemetry, and serves from PostgreSQL; `RedisTokenBucketRateLimiter` switches to degraded local rate limits rather than failing open completely or crashing requests.
- **Worker crash during AI/RAG/notification job**: Jobs hold a time-bounded `lease_expires_at`; once expired, `recoverExpiredLeases` returns stale `RUNNING` jobs to `RETRYABLE`/`QUEUED`.

### Scalability Approach
Write scaling centers on batch ingestion, SHA-256 deduplication, partitioned Kafka topics (`3` partitions by default, keyed by `projectId`/`serviceId`), `FOR UPDATE SKIP LOCKED` horizontal worker claiming, partial/composite PostgreSQL indexes (`V11__phase11_performance_indexes.sql`), project-isolated Redis read caching with per-key stampede locking, and Redis Pub/Sub SSE cross-instance fan-out (`RedisPubSubCrossInstanceBus`).

### AI Security Approach
Defense-in-depth across four controls:
1. `LogSanitizer` scrubs bearer tokens, passwords, and API-key patterns before logs leave to any LLM.
2. Prompt templates explicitly fence retrieved logs/runbooks as untrusted data.
3. `IncidentInvestigationTools` injects `projectId` and `incidentId` server-side—never from LLM arguments—exposes read-only lookup methods only, and aborts after `maxCalls`.
4. `AiResponseValidator` parses structured output and drops/fails hypotheses citing IDs not present in the scoped incident evidence set.

### Realistic Future Improvements
1. Install `@playwright/test` and `playwright.config.ts` (once online) to activate `npm run test:e2e`.
2. Declarative PostgreSQL time-partitioning for `log_events` alongside existing `LogRetentionScheduler` and `OutboxAndReceiptRetentionService`.
3. Interactive Prometheus/Grafana/Playwright/k6 baseline execution and `Testcontainers` verification in a Docker-enabled host or GitHub Actions runner.
