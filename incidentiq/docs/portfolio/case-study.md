# IncidentIQ — Architecture & Engineering Case Study

## 1. Project Overview
**IncidentIQ** is an AI-powered production incident management platform built as a personal backend and full-stack software engineering portfolio system. It unifies structured log ingestion, asynchronous Kafka event processing, deterministic sliding-window incident detection, collaborative incident triage, evidence-grounded AI root cause analysis (RCA), and hybrid `pgvector` + full-text RAG into a single modular codebase.

## 2. Problem Being Solved
Engineering teams operating distributed backend services routinely face three compounding operational bottlenecks:
1. High-volume structured application logs bury actionable stack traces during partial outages.
2. Direct broker calls inside HTTP ingestion paths risk losing telemetry or triggering duplicate incident alerts when network partitions occur.
3. Unbounded LLM integrations risk prompt injection, cross-tenant data leakage, and fabricated citations when investigators rely on past runbooks and postmortems.

## 3. Target Users
- **Backend & Platform Engineers**: Register services, rotate ingestion credentials, search logs by trace/correlation IDs, and manage service lifecycle states.
- **SREs & Incident Responders**: Acknowledge, investigate, mitigate, link, merge, and resolve incidents while reviewing structured AI hypotheses and runbook citations.
- **Technical Reviewers & Recruiters**: Explore the system safely via the interactive `/demo` Commerce Platform sandbox without provisioning infrastructure.

## 4. Functional Requirements Implemented
- RS256 JWT authentication with Argon2id password hashing, single-flight refresh rotation, and reuse-triggered family revocation (`auth`, `user`).
- Project-scoped RBAC (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`) and immutable audit logs (`project`, `audit`).
- Monitored service management and HMAC-SHA256 one-time API credentials (`service`).
- Authenticated single/batch log ingestion with secret redaction, SHA-256 deduplication, and cursor search (`ingestion`).
- Atomic PostgreSQL Transactional Outbox (`FOR UPDATE SKIP LOCKED`), Kafka producers/consumers, `consumer_receipts`, `.DLT` replay (`messaging`).
- Sliding-window incident detection (`ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, `CRITICAL_EVENT`), fingerprinting, and recovery (`detection`).
- Incident state machine with `version` optimistic locking (`409`), timeline, comments, evidence, relationships, postmortems (`incident`).
- Durable 3-phase AI RCA jobs, secret scrubbing, read-only bounded tools, and 9-stage `AiResponseValidator` (`analysis`).
- Heading-aware chunking, PostgreSQL `pgvector` + GIN `tsvector` hybrid RRF search (`rag`).
- Real-time Bearer SSE streams, SMTP email, quiet hours, and AES-GCM encrypted HMAC webhooks with SSRF blocking (`notification`, `dashboard`).
- Public product landing page (`/`), SDK & developer docs portal (`/docs/*`), and isolated `Commerce Platform` demo sandbox (`/demo`).

## 5. Nonfunctional Requirements & Enforced Guardrails
- Framework-free domain packages and acyclic inter-module dependencies enforced automatically by **35 ArchUnit rules** (`ArchitectureFitnessTest`).
- Bounded resource pools (HikariCP, Tomcat, bounded thread pools with graceful `DisposableBean` shutdown, `10 MB` multipart cap / `413` mapping).
- Fail-fast `prod` startup validation (`ProductionConfigurationValidator`) banning missing RSA keys, short HMAC secrets, wildcard CORS, or private SSRF webhooks.

## 6. Architecture
IncidentIQ is built as a **Hexagonal Modular Monolith** following Package-by-Feature (`com.incidentiq.<module>.{domain, application, infrastructure}`) paired with a feature-based React 18 + TypeScript SPA (`frontend/src/features/`). Internal cross-module calls cross strictly through public `application.port.in` / `application.port.out` contracts and Kafka topics.

## 7. Technology Decisions
- **Modular Monolith vs. Microservices**: Keeps ingestion, outbox persistence, and detection schema evolution ACID-transactional under Flyway `V1`–`V11` while retaining Kafka topic seams for future extraction.
- **JPA + JdbcTemplate Hybrid**: Uses Spring Data JPA for identity/project/service lifecycle and `NamedParameterJdbcTemplate` for bulk batch log ingestion, `FOR UPDATE SKIP LOCKED` claims, and `pgvector` cosine queries.
- **Spring AI + Test Profiles**: Real `OpenAiProviderAdapter` and `OllamaProviderAdapter` co-exist with deterministic `@Profile("test")` adapters so CI requires zero paid keys.

## 8. Database Design
Schema integrity spans 11 sequential Flyway migrations (`V1`–`V11`) with composite foreign keys, uniqueness constraints (`primary_detection_episode_id`, `(consumer_group, event_id)`), optimistic `version` columns, `tsvector` GIN search vectors, and `pgvector` `vector` embeddings.

## 9. Kafka Event Processing
Ingestion and lifecycle transitions enqueue serialized envelopes in `outbox_events` inside the domain transaction. `OutboxPublishCoordinator` claims batches with `claimToken` leases outside transactions, publishes with `acks=all` + idempotent producer, propagates `traceparent`/`X-Correlation-Id`, and relies on idempotent PostgreSQL `consumer_receipts`.

## 10. Detection Algorithms
`DetectionEngineService` computes deterministic SHA-256 error fingerprints, evaluates rolling time-window observations cleanly, applies cooldown windows, prevents duplicate episode incidents via database constraints, and transitions active candidates back to `RECOVERED` on clean observation windows.

## 11. AI & RAG Integration
`InvestigationExecutionService` never executes LLM calls inside open SQL transactions. Context logs pass through `ContextSanitizer`, retrieval merges `pgvector` semantic candidates and `tsvector` keyword hits via **Reciprocal Rank Fusion (`rrf_k = 60`)**, and `AiResponseValidator` fails jobs if any hypothesis cites missing evidence IDs.

## 12. Security Mechanisms
- Dual filter chains isolate `/api/v1/logs/ingest/**` (`X-IncidentIQ-API-Key` + CORS allowlisted preflight) from human RS256 Bearer JWT APIs.
- Redis Lua scripts & backpressure filters return RFC 9457 `429`/`503` + `Retry-After`.
- Nginx enforces TLSv1.2/1.3, HSTS, strict CSP (`default-src 'self'`), and blocks external `/actuator/prometheus` & `/swagger-ui` access in `prod`.

## 13. Reliability Patterns
Transactional Outbox, lease-token worker fencing (`claimUntil`), Resilience4j circuit breakers, Redis cache-aside stampede locks with jittered TTLs, graceful in-memory fallback on Redis disruption, and non-buffered SSE with automatic membership revocation (`60s` sweep).

## 14. Testing Strategy
- Backend Unit, Slice, WebSecurity, Architecture (`35` ArchUnit checks), and Deterministic AI/RAG Eval (`Maven Surefire`).
- Backend Testcontainers (`PostgreSQL+pgvector`, `Kafka`, `Redis`) Integration Suites (`12` Failsafe IT classes; requires Docker Engine).
- Frontend Strict Typecheck, Vitest component/integration tests, Vite production bundle verification, and Playwright E2E spec (`frontend/e2e/incidentiq.spec.ts`).

## 15. Deployment Approach
Reproducible single-host container deployment using multi-stage backend (`Dockerfile`) and frontend (`frontend/Dockerfile`) images orchestrated via `compose.prod.yml` behind Nginx reverse proxy, backed by Prometheus, Grafana, Alertmanager, OpenTelemetry Collector, and Tempo.

## 16. Verified Technical Achievements
- Strictly zero unresolved release-blocking defects across backend WebSecurity/domain/ArchUnit checks and frontend contracts.
- Multi-stage CORS ingestion preflight, RFC 9457 field validation extraction, 10 MB multipart runbook alignment (`413`), and URL state persistence verified cleanly via automated tests.

## 17. Real Product Screenshots

### Operational Command Overview
![IncidentIQ Operational Overview](../assets/screenshots/overview.png)

### Incident Investigation Workspace
![IncidentIQ Incident Workspace](../assets/screenshots/incident.png)

### Mobile Log Explorer
![IncidentIQ Mobile Log Explorer](../assets/screenshots/mobile-logs.png)

*(Captures recorded from the live local UI using synthetic test data; see [known-limitations.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/release/known-limitations.md) for offline container test limits.)*

## 18. Known Limitations
- Local host lacked an active Docker Desktop daemon (`dockerDesktopLinuxEngine`), leaving Testcontainers ITs, live Compose boot, `k6` load benchmarks, Playwright runtime execution, and live OpenAI/Ollama accuracy testing blocked offline.
- `log_events` relies on scheduled retention deletion rather than declarative PostgreSQL time partitioning.

## 19. Engineering Trade-Offs
- Client-side fallback inside `/demo` (`DETERMINISTIC_BROWSER_SANDBOX`) ensures reviewers on static previews can explore workflows immediately while keeping live Spring Boot `/api/v1/demo/**` opt-in (`INCIDENTIQ_DEMO_ENABLED`).
- Keeping an explicit monolith instead of premature microservices prevented cross-service distributed transaction bugs.

## 20. Future Improvements
- Execute full CI Testcontainers, Playwright, and `k6` pipelines on Docker-enabled GitHub Actions Linux runners.
- Introduce declarative PostgreSQL partitioning for high-volume `log_events` retention.
- Upgrade dev/frontend `zod` dependency safely across major version validation tests.
