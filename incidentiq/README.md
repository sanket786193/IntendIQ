# IncidentIQ — AI-Powered Production Incident Management Platform

**IncidentIQ** is a production-grade incident intelligence platform designed to ingest structured microservice logs at high throughput, detect anomalous error bursts automatically, manage the full incident response lifecycle, and generate **evidence-grounded AI root cause analyses (RCA)** augmented by **pgvector + PostgreSQL full-text RAG** over runbooks and historical postmortems.

> **Project Status & Honest Verification Scope**: IncidentIQ **`v1.0.0-rc1`** is a flagship personal portfolio system ready for technical evaluation (`READY_FOR_PORTFOLIO_WITH_LIMITATIONS`). All runnable backend verification suites (**`182 / 182`** Surefire tests across `1,058` main & `66` test Java files, including **`35 / 35` ArchUnit rules** and `com.incidentiq.demo` isolation tests) and frontend checks (**`30 / 30`** Vitest tests, strict TypeScript typecheck, and Vite production bundle) pass cleanly. Docker Desktop (`dockerDesktopLinuxEngine`), `psql`, and `k6` are offline in this host environment, so Testcontainers (`12` Failsafe `*IntegrationTest` classes), live Compose boot, live Playwright E2E execution, `k6` benchmarks, and live OpenAI/Ollama evaluations remain documented as **blocked pending a Docker-enabled host**. See [final-release-report.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/release/final-release-report.md).

---

## 1. Problem Statement & Proposed Solution

### Problem Statement
During production incidents, engineering teams struggle with three recurring bottlenecks:
1. **Alert Fatigue & Delayed Detection**: Raw application logs flood collectors while fragmented thresholds trigger duplicate pages instead of grouped incidents.
2. **Fragile Event Pipelines**: Calling message brokers directly inside HTTP handlers risks losing logs or duplicating downstream alerts under partial failures.
3. **Slow, Ungrounded Triage**: On-call engineers manually correlate stack traces, hunt through stale wikis/runbooks, and lack trustworthy automation—while naive LLM wrappers risk prompt injection, cross-tenant leakage, and fabricated citations.

### Proposed Solution
IncidentIQ consolidates the full observability-to-resolution workflow into a **Hexagonal Modular Monolith**:
- **Durable Ingestion**: Service-key-authenticated batch log ingestion writes deduplicated logs and outbox events atomically in PostgreSQL.
- **Reliable Asynchronous Processing**: Lease-based `FOR UPDATE SKIP LOCKED` outbox polling publishes partitioned Kafka events consumed idempotently (`consumer_receipts`) with retry/dead-letter handling.
- **Automated Detection & Lifecycle**: Sliding-window rules create correlated incidents with optimistic concurrency control, audit timelines, MTTA/MTTR metrics, and live SSE responder updates.
- **Grounded AI & Hybrid RAG**: Lease-backed investigation jobs scrub secrets (`ContextSanitizer` / `LogSanitizer`), retrieve historical runbooks via pgvector + `tsvector` Reciprocal Rank Fusion (RRF), restrict LLMs to read-only project-scoped tools, and reject unverified citations (`AiResponseValidator`).

---

## 2. Key Features

- **Authentication & Security**: RS256 JWT access tokens, refresh token rotation with token-family reuse revocation, Argon2id user password hashing (`DelegatingPasswordEncoder`), fail-fast `prod` startup validation (`ProductionConfigurationValidator`), and audit logs.
- **Multi-Tenant Project & Service Management**: Strict project isolation with project-scoped RBAC (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`), service registry, one-time API keys stored via HMAC-SHA256 (`SecureServiceCredentialCryptoAdapter`), and masked credential views.
- **High-Throughput Log Ingestion**: Single/batch log ingestion with payload normalization, secret redaction, SHA-256 deduplication (`ON CONFLICT DO NOTHING`), cursor-based log search, and keyset pagination.
- **Event-Driven Messaging Core**: PostgreSQL Transactional Outbox (`outbox_events`), partitioned Apache Kafka topics, `consumer_receipts` idempotent consumption, and domain `.dlt` dead-letter topics.
- **Sliding-Window Detection Engine**: `ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, and `CRITICAL_EVENT` strategies with deterministic fingerprinting, episode deduplication, cooldown enforcement, and non-destructive state recovery.
- **Incident Lifecycle & Collaboration**: `OPEN` -> `ACKNOWLEDGED` -> `INVESTIGATING` -> `MITIGATED` -> `RESOLVED` (with `OPEN` reopen and `MERGED` terminal), responder assignments, immutable timeline events, comments, evidence attachments, response cycle tracking, and postmortems.
- **AI Root Cause Analysis (`Spring AI`)**: Persistent `investigation_jobs`, `OpenAiProviderAdapter` + `OllamaProviderAdapter` + deterministic test provider, strict read-only `IncidentInvestigationTools`, token budget guards, and `AiResponseValidator`.
- **Hybrid Knowledge Base & RAG (`pgvector`)**: Structural Markdown chunking, embedding caching, pgvector cosine similarity + PostgreSQL GIN `tsvector` full-text search merged via Reciprocal Rank Fusion (RRF), plus citation provenance tracking.
- **Notifications & Live Dashboard**: RBAC-filtered notification routing across In-App + real-time **SSE** (`/api/v1/projects/{projectId}/events/stream`), SSRF-validated Webhook/Slack adapters (`WebhookUrlValidator`), encrypted webhook secrets (`AesSecretCipherAdapter`), and Email (SMTP).
- **Reliability & Observability**: Project-isolated Redis Cache-Aside with per-key stampede guards, Lua distributed token-bucket rate limiting, outbox backlog backpressure (`429`/`503` + `Retry-After`), graceful degradation on Redis/Kafka/AI failure, Prometheus metrics, Grafana dashboards, and OpenTelemetry tracing.

---

## 3. Screenshots & Interactive Experience

### Public Product Surface (`/`, `/demo`, `/docs/*`)
- **Product Landing Page (`/`)**: Technical problem/solution overview, 8-stage architecture flow, real screenshot previews, technology matrix, and repository/architecture navigation.
- **Interactive Demo (`/demo`)**: Isolated **Commerce Platform** synthetic workspace (`Payment Service`, `Order Service`, `Inventory Service`, `Authentication Service`, `Notification Service`) with 4 failure simulation scenarios, rate/AI quota limits, 11-step guided walkthrough, and dual mode support (`Connected Backend Demo API` + explicit `Deterministic Browser Sandbox` offline fallback).
- **Developer Docs Portal (`/docs/*`)**: Interactive REST conventions, architecture breakdown, and copyable single/batch ingestion examples for Java & Spring Boot, Go, Python, Node.js, and cURL using env-var credentials.

### Real Application Captures (Synthetic Data)

![Operational Command Overview](docs/assets/screenshots/overview.png)
![Incident Investigation Workspace](docs/assets/screenshots/incident.png)
![Mobile Log Explorer](docs/assets/screenshots/mobile-logs.png)

*(Additional screens such as Grafana panels and extra runtime views can be inspected via `./scripts/demo/run-end-to-end-demo.sh` once Docker Desktop is started. See [demo-video-script.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/portfolio/demo-video-script.md) and [final-demo-script.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/portfolio/final-demo-script.md).)*

---

## 4. System Architecture

IncidentIQ follows a **Modular Monolith** using **Hexagonal Architecture (Ports & Adapters)**, **Domain-Driven Design (DDD)**, and **Event-Driven Architecture**, enforced automatically by **35 ArchUnit rules** (`ArchitectureFitnessTest`).

```text
[Monitored Services] --(X-IncidentIQ-API-Key)--> [LogIngestionController]
[React + TS SPA]     --(JWT Bearer / SSE)--> [Nginx Proxy] --> [Spring Boot 4.2 Modular Monolith]
                                                                 |-- PostgreSQL 16 + pgvector (V1-V11)
                                                                 |-- Apache Kafka (Outbox -> Consumers -> DLT)
                                                                 |-- Redis 7 (Cache-Aside + Lua Token Buckets)
                                                                 '-- OpenAI / Ollama (Optional AI & Embeddings)
```

All 24 architecture, sequence, ER, state-machine, CI/CD, and failure-recovery diagrams are maintained in [docs/architecture/system-diagrams.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/architecture/system-diagrams.md).

### Feature Modules (`com.incidentiq.*`)
| Module | Responsibility |
|---|---|
| `auth` | Registration, login, RS256 JWT minting, refresh family rotation, auth audit logging |
| `user` | User profile & platform admin account management |
| `project` | Multi-tenant projects, memberships, role-based access control |
| `service` | Monitored services and HMAC-SHA256 API credential lifecycle |
| `audit` | Project-scoped security audit history |
| `ingestion` | Authenticated batch ingestion, normalization, deduplication, cursor search |
| `messaging` | Transactional Outbox (`FOR UPDATE SKIP LOCKED`), Kafka producers/consumers, DLT, `consumer_receipts` |
| `detection` | Rule definitions, sliding-window observations, fingerprinting, clean recovery |
| `incident` | Incident state machine, optimistic locking, timeline, comments, resolution, postmortems |
| `analysis` | Lease-backed AI investigation jobs, prompt isolation, read-only tools, citation validation |
| `rag` | Document versioning, chunking, embedding cache, pgvector + FTS RRF hybrid retrieval |
| `notification` | Member/preference resolution, SSE emitter broker, SSRF-checked Webhook/Slack/Email delivery |
| `dashboard` | Operational MTTA/MTTR/incident/service statistics backed by Redis Cache-Aside |
| Cross-cutting | `security`, `reliability`, `monitoring`, `common`, `config` |

---

## 5. Technology Stack

| Layer | Technology |
|---|---|
| Language & Runtime | Java 21, Spring Boot 4.2.0 |
| Persistence & Search | PostgreSQL 16 + `pgvector`, Spring Data JPA + Hibernate (`@Entity` repos) & `NamedParameterJdbcTemplate` hybrid, Flyway (`V1`–`V11`), HikariCP |
| Messaging | Apache Kafka (Spring Kafka, KRaft single-node in Compose) |
| Caching & Limiting | Redis 7 (Lettuce, Lua token-bucket scripts, Cache-Aside) |
| AI & Embeddings | Spring AI 2.1.0 (`OpenAiProviderAdapter`, `OllamaProviderAdapter`, deterministic test double) |
| Frontend | React 18, TypeScript, Vite 6, TanStack Query, Tailwind CSS, Vitest |
| Security & Docs | Spring Security (`RS256` JWT + HMAC API Keys), AES-GCM Cipher, SpringDoc OpenAPI 3.1 |
| Observability | Micrometer, Prometheus, Grafana, OpenTelemetry Collector, Grafana Tempo |
| Quality & Build | Maven Wrapper, JUnit 5, Mockito, AssertJ, ArchUnit 1.4.2, JaCoCo 0.8.13, Testcontainers, k6 |
| Deployment & CI | Docker, Docker Compose (`compose.yml` & `compose.prod.yml`), Nginx, GitHub Actions |

---

## 6. Design Patterns & Key Workflows

### Design Patterns Applied
- **Hexagonal Architecture (Ports & Adapters)**: Domain packages have zero Spring/SQL dependencies; controllers and consumers depend strictly on `application.port.in`, adapters implement `application.port.out`.
- **Transactional Outbox Pattern + `FOR UPDATE SKIP LOCKED`**: Single-transaction commit to `log_events`/`incidents` + `outbox_events` eliminates dual-write inconsistency.
- **Idempotent Consumer**: `consumer_receipts` unique key guarantees redelivered Kafka messages produce zero duplicate incidents or notifications.
- **Cache-Aside + Single-Flight Stampede Guard + Jittered TTL**: Protects PostgreSQL under heavy dashboard polling.
- **Circuit Breaker / Graceful Degradation**: Redis failures fall back cleanly to PostgreSQL/in-memory buckets; Kafka downtime queues safely in `outbox_events`.

### Event-Driven Processing Workflow
1. Service posts batch logs to `/api/v1/logs/batch` using `X-IncidentIQ-API-Key`.
2. Auth & rate-limit filters verify credential HMAC hash, Redis token bucket, and outbox backlog thresholds.
3. `LogIngestionService` normalizes, scrubs secrets, deduplicates via SHA-256, and writes `log_events` + `outbox_events` atomically.
4. `OutboxPublishCoordinator` publishes `incidentiq.logs.ingested` to Kafka.
5. `KafkaDetectionLogConsumer` (`consumer_receipts` idempotent check) runs sliding-window detection (`DetectionEngineService`); matched candidates emit `incidentiq.incidents.detected` to `KafkaIncidentDetectedConsumer` / `AutomaticIncidentCreationService` to create/correlate an `OPEN` incident.

### AI Investigation & RAG Workflows
1. Incident triggers (or operator requests) an `investigation_jobs` row (`QUEUED`).
2. `InvestigationExecutionService` claims a time-bounded lease inside `TransactionTemplate`, assembles `LogSanitizer`-scrubbed incident context, and calls `RagHistoricalContextAdapter`.
3. `KnowledgeRetrievalService` queries `pgvector` cosine similarity + PostgreSQL GIN `tsvector` FTS scoped strictly to `project_id`, merging via **Reciprocal Rank Fusion (RRF)**.
4. LLM receives fenced untrusted logs + read-only `IncidentInvestigationTools` (server-bound `projectId`/`incidentId` and strict `maxCalls`).
5. `AiResponseValidator` checks every cited evidence ID against persisted logs/chunks before persisting `incident_analyses` -> `COMPLETED`.

---

## 7. Repository Structure

```text
.
├── .github/workflows/          # CI verification (ci.yml) & release image/SBOM pipeline (release.yml)
└── incidentiq/
    ├── src/main/java/com/incidentiq/   # 13 feature modules + cross-cutting packages
    ├── src/main/resources/
    │   ├── application*.yml            # Base, dev, and fail-fast prod profiles
    │   └── db/migration/               # Sequential Flyway SQL migrations V1..V11
    ├── src/test/java/com/incidentiq/   # Unit, slice, security, AI/RAG eval, ArchUnit & Testcontainers ITs
    ├── frontend/                       # React 18 + TypeScript + Vite SPA & Vitest tests
    ├── infra/                          # Nginx TLS/SSE configs, Prometheus alerts, Grafana, OTel, Tempo
    ├── performance/k6/                 # Load & stress test scenarios
    ├── scripts/                        # backup/, deployment/, demo/ automation scripts
    ├── examples/log-generator/         # Java 21 synthetic traffic generator
    ├── docs/                           # Architecture, OpenAPI, Postman, audit, security, portfolio docs
    ├── compose.yml                     # Local full-stack orchestration
    ├── compose.prod.yml                # Production-hardened single-host Compose orchestration
    ├── Dockerfile                      # Multi-stage Java 21 non-root backend image
    └── .env.example                    # Placeholder-only environment template
```

---

## 8. Prerequisites & Local Setup

### Prerequisites
- **Java 21** (or newer JDK compiling with `--release 21`) & Maven Wrapper (`./mvnw` / `.\mvnw.cmd`)
- **Node.js 20+** & **npm** (for `incidentiq/frontend`)
- **Docker Engine + Docker Compose v2** (required to start PostgreSQL+pgvector, Kafka, Redis, Testcontainers `*IntegrationTest`, and observability containers)

### Local Setup
1. Copy environment placeholders (never commit real `.env` files):
   ```bash
   cd incidentiq
   cp .env.example .env
   ```
2. Start backing infrastructure (PostgreSQL+pgvector, Kafka, Redis; optionally add `--profile observability` or `--profile ai-local`):
   ```bash
   docker compose up -d postgres kafka redis
   ```
3. Run the backend locally (`dev` profile generates ephemeral dev JWT/crypto defaults unless overridden):
   ```bash
   # Linux/macOS
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
   ```
   ```powershell
   # Windows PowerShell
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```
4. Run the React frontend dev server:
   ```bash
   cd frontend
   npm ci
   npm run dev
   ```
5. Verify database migrations: Flyway automatically executes `src/main/resources/db/migration/V1__*.sql` through `V11__*.sql` at startup (`validate` enforced in `prod`).

### Key Environment Variables (`.env.example`)
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: PostgreSQL JDBC URL & credentials
- `KAFKA_BOOTSTRAP_SERVERS`: Kafka broker endpoints
- `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`: Redis cache & rate-limit connection (non-default password enforced in `prod`)
- `JWT_PUBLIC_KEY_LOCATION`, `JWT_PRIVATE_KEY_LOCATION`, `JWT_EPHEMERAL_TEST_KEYS=false`: RS256 key configuration
- `SERVICE_CREDENTIAL_HMAC_SECRET`: Minimum 32-character secret for service keys & webhook cipher (enforced fail-fast in `prod`)
- `INCIDENTIQ_AI_PROVIDER`, `INCIDENTIQ_EMBEDDING_PROVIDER`, `OPENAI_API_KEY`, `OLLAMA_BASE_URL`: AI & embedding provider selection (`mock`/`openai`/`ollama`)
- `CORS_ALLOWED_ORIGIN`, `APP_BASE_URL`: Explicit allowed frontend origin (wildcards rejected in `prod`)

---

## 9. API Documentation & Demo

### OpenAPI & Postman
- Exported OpenAPI 3.1.0 specification: [docs/api/openapi.json](file:///c:/Second-Project/incidentiq/incidentiq/docs/api/openapi.json) (`10,278` lines generated directly from live Spring MVC controllers).
- In non-production profiles (`springdoc.api-docs.enabled=true`), Swagger UI is available at `http://localhost:8080/swagger-ui/index.html` and automatically disabled in `prod`.
- Complete Postman collection & environment: [docs/api/postman/](file:///c:/Second-Project/incidentiq/incidentiq/docs/api/postman/README.md).

### Reproducible Local Demo
Once Docker infrastructure and backend are running:
```bash
cd incidentiq
./scripts/demo/run-end-to-end-demo.sh
```
This seeds the synthetic **E-Commerce Platform** project (`Payment Service`, `Order Service`, etc.), runbooks, detection rules, normal traffic (`LogGenerator.java` / script), and a controlled failure burst to trigger incident detection, AI investigation, knowledge retrieval, and resolution. Clean up demo state safely via `./scripts/demo/reset-demo-data.sh`.

---

## 10. Testing, Coverage & Benchmark Verification

### Verification Commands
```bash
# Backend unit, slice, security, AI/RAG eval & ArchUnit tests + JaCoCo + boot repackage (skips Docker ITs)
cd incidentiq
./mvnw clean verify -DskipITs

# Full verification including Testcontainers *IntegrationTest suites (requires Docker daemon)
./mvnw clean verify

# Frontend lint, tests & production build
cd frontend
npm run lint && npm test && npm run build
```

### Observed Verification Results (Latest `1.0.0-rc1` Run — Host Docker Offline)
- **Backend Unit / Slice / ArchUnit Suite (`.\mvnw.cmd clean verify -o -B -DskipITs`)**:
  - `1,058` main Java files & `66` test Java files compiled (`Java --release 21`) -> `BUILD SUCCESS` (`01:36 min`), packaged `target/incidentiq-1.0.0-rc1.jar`.
  - **Surefire**: **`182 / 182` tests passed** (`0` failures, `0` errors, `0` skipped), including `35` ArchUnit rules, security slice tests, isolated demo workspace/rate-limit/quota tests, CORS & `413` multipart regression tests, production validator fail-fast tests, and `20` AI + `20` RAG deterministic evaluation tests.
  - **Failsafe Integration Tests**: `11` `*IntegrationTest` classes + `1` `*ApplicationTests` skipped via `-DskipITs` because local Docker Desktop daemon is offline.
- **Backend Code Coverage (JaCoCo `0.8.13`, non-Docker run across `981` classes)**:
  - Overall: `49.74%` instruction (`54,320 / 109,199`), `50.07%` line (`10,886 / 21,742`), `36.21%` branch (`2,648 / 7,313`) — persistence/Kafka/Redis integration adapters execute inside the skipped Testcontainers ITs.
- **Frontend (`npm run typecheck; npm test; npm run build`)**:
  - TypeScript typecheck (`tsc --noEmit -p tsconfig.app.json`): **PASS (`0` errors)**
  - Vitest (`workflows`, `app`, `ui-workflows`, `f5-release`): **`30 / 30` tests passed** across **`4` suites**
  - Production Vite bundle (`dist/`): **PASS (`7.61s`, `2,122` modules)** — main entry `68.49 kB` (`18.53 kB` gzip), lazy `LandingPage` `20.26 kB`, `DocsPortalPage` `21.64 kB`, `DemoWorkspacePage` `33.78 kB`.
  - Playwright E2E ([incidentiq.spec.ts](file:///c:/Second-Project/incidentiq/incidentiq/frontend/e2e/incidentiq.spec.ts)): updated for Phase F5 public/demo routes; execution awaits a live Docker-backed stack.
- **Performance Benchmarks**: k6 scripts reside in `performance/k6/` (batch payload/status checks aligned in Phase F5); `k6` is not installed locally and live measurements remain unexecuted pending a running Docker stack ([final-benchmark-report.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/performance/final-benchmark-report.md)).

---

## 11. Security & Reliability Guarantees

- **Zero Hardcoded Prod Fallbacks**: `ProductionConfigurationValidator`, `AesSecretCipherAdapter`, and `SecureServiceCredentialCryptoAdapter` abort startup under `prod` if keys, HMAC secrets (>= 32 chars), or Redis passwords are weak/missing.
- **Tenant Isolation**: Project authorization enforced on every API boundary; cache keys and SQL queries scope strictly by `project_id`; SQL `ILIKE` filters escape wildcards (`\`, `%`, `_`).
- **SSRF & Secret Protection**: `WebhookUrlValidator` blocks private/loopback/link-local targets when `allow-private-targets=false`; `ContextSanitizer` / `LogSanitizer` mask credentials before AI prompts; `AiResponseValidator` rejects hallucinated evidence references.
- **NPM Audit Transparency**: 7 npm advisories (`3` moderate, `2` high including runtime `zod < 4.6.6`, `2` critical dev-only `tinypool`) are recorded candidly in [npm-audit-report.json](file:///c:/Second-Project/incidentiq/incidentiq/docs/security/npm-audit-report.json) and [final-security-audit.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/security/final-security-audit.md).
- **Failure Guarantees**: Outbox commits protect accepted logs across Kafka outages; `FOR UPDATE SKIP LOCKED` + lease recovery rescue stalled worker jobs; Redis unavailability triggers PostgreSQL cache bypass + local rate-limit fallback.

---

## 12. Production-Style Deployment

Single-host production orchestration is configured via [compose.prod.yml](file:///c:/Second-Project/incidentiq/incidentiq/compose.prod.yml), multi-stage Dockerfiles ([Dockerfile](file:///c:/Second-Project/incidentiq/incidentiq/Dockerfile), [frontend/Dockerfile](file:///c:/Second-Project/incidentiq/incidentiq/frontend/Dockerfile)), Nginx TLS/SSE proxy configs ([infra/nginx/](file:///c:/Second-Project/incidentiq/incidentiq/infra/nginx/README.md)), deployment scripts ([scripts/deployment/](file:///c:/Second-Project/incidentiq/incidentiq/scripts/deployment/deploy.sh)), and PostgreSQL backup/restore scripts ([scripts/backup/](file:///c:/Second-Project/incidentiq/incidentiq/scripts/backup/backup-postgres.sh)).

```bash
cd incidentiq
cp .env.example .env   # populate strong prod secrets before starting
docker compose -f compose.prod.yml up -d --build
```

See [cloud-deployment-guide.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/deployment/cloud-deployment-guide.md) for VM sizing, verified pricing estimates, DNS/TLS setup, and backup schedules. *(Single-host Compose is intended for portfolio/single-node deployment and is not a multi-node HA cluster.)*

---

## 13. Architecture Trade-Offs, Known Limitations & Future Improvements

### Architecture Trade-Offs
- **Modular Monolith vs. Microservices**: Chosen to guarantee single-transaction outbox consistency and rapid refactorability while leaving clear Kafka seams for future extraction.
- **Shared Schema Multi-Tenancy vs. Schema-per-Tenant**: Simplifies Flyway upgrades (`V1`–`V11`) and connection pooling, requiring disciplined `project_id` enforcement verified by tests.
- **JPA + JdbcTemplate Hybrid**: Uses Spring Data JPA + Hibernate for identity/project/service/audit entities and `NamedParameterJdbcTemplate` for high-throughput batch ingestion, `FOR UPDATE SKIP LOCKED` polling, and `pgvector` cosine/FTS queries.

### Known Limitations
1. **Docker Offline Blockers**: Testcontainers ITs, container builds, live k6 benchmarks, Playwright runs (`@playwright/test` also absent from `package.json`), and live `pg_dump` restore verification await a host with Docker Engine active.
2. **Stateless JWT Window on User Disable**: Active short-lived JWTs (`15m` default) remain valid until expiry if an account is disabled (`RefreshTokenService`, login, and password change enforce `UserStatus`).
3. **Single-Table Logs & Outbox at Scale**: Scheduled retention jobs exist (`LogRetentionScheduler`, `OutboxAndReceiptRetentionService`, `DetectionObservationRetentionService`), while native declarative table partitioning on `log_events` is not yet configured for multi-terabyte long-term growth.
4. **Live AI Provider Cost & Latency Unverified**: Verified with deterministic fixtures; live OpenAI API billing/latency and GPU-backed Ollama throughput depend on user-supplied credentials/hardware.

### Future Improvements
- Add declarative PostgreSQL time partitioning on `log_events` alongside existing retention schedulers.
- Upgrade `zod` and dev Vitest/Vite toolchain dependencies, and install `@playwright/test` + `playwright.config.ts` to activate `npm run test:e2e`.
- Remove unused starters in `pom.xml` (`spring-boot-starter-websocket`, `spring-boot-starter-security-oauth2-client`, `spring-ai-starter-mcp-client`) or enable their features explicitly.
- Upgrade `zod` and dev Vitest/Vite toolchain dependencies after major-version compatibility testing.
- Execute CI Testcontainers + k6 + Playwright pipeline on GitHub Actions Linux runners and capture live portfolio screenshots.

---

## 14. License

No OSS license file (`LICENSE`) is currently selected in this repository. Unless an explicit license is added by the repository owner, all rights remain reserved.
