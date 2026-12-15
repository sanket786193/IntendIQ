# IncidentIQ — Technical Interview Preparation Guide (64 Project-Specific Q&As)

All questions, answers, follow-ups, and trade-offs below are grounded strictly in the implemented IncidentIQ codebase.

---

## Section 1 — Java 21 & Spring Boot (Q1–Q9)

### Q1. How is dependency injection structured across IncidentIQ modules?
**Answer**: Controllers, application use cases, and infrastructure adapters use constructor injection cleanly without field-level `@Autowired` injection (enforced by ArchUnit rules in `ArchitectureFitnessTest`). Where a helper class exposes an alternative package/test constructor—for example `AesSecretCipherAdapter` and `SecureServiceCredentialCryptoAdapter`—Spring's active DI constructor is explicitly annotated with `@Autowired` alongside Spring's `Environment` to guarantee fail-fast validation in `prod` while preserving lightweight unit-test instantiation.
**Follow-up**: *Why avoid `@Autowired` on fields?* Field injection hides mandatory collaborators, prevents `final` immutability, and forces reflection or Spring container boot in simple unit tests.

### Q2. Where and how is transaction management configured, and what subtle transaction bug did you catch in Phase 12?
**Answer**: Standard synchronous use cases (e.g., log ingestion batch writes, incident transitions, knowledge version inserts) use `@Transactional`. However, long-running worker execution (`InvestigationExecutionService` for AI RCA and `IndexingExecutionService` for RAG embeddings) uses Spring's programmatic `TransactionTemplate` for claim/commit steps while keeping remote LLM and embedding calls outside database transactions. During Phase 12 auditing, we discovered that `recoverExpiredLeases()` in both `InvestigationExecutionService` and `IndexingExecutionService` called `repository.recoverExpiredLeases(...)` *outside* `transactionTemplate.execute(...)` despite holding a JDBC write. Wrapping `recoverExpiredLeases` inside `transactionTemplate.execute(...)` fixed the transaction boundary.
**Follow-up**: *What happens if you hold `@Transactional` during an OpenAI HTTP call?* HikariCP holds a physical PostgreSQL connection hostage for 10–30 seconds per LLM call, exhausting the pool under mild concurrency and risking aborted rollbacks on transient HTTP glitches.

### Q3. Why does IncidentIQ combine Spring Data JPA (`@Entity`) and `NamedParameterJdbcTemplate`?
**Answer**: IncidentIQ uses Spring Data JPA + Hibernate (`spring-boot-starter-data-jpa`, `ddl-auto: validate` in `prod`) for identity, project, service, and audit entities where ORM mappings and optimistic locking shine, paired with `NamedParameterJdbcTemplate` for high-throughput `ON CONFLICT DO NOTHING` batch log writes, `pgvector` cosine distance / GIN `tsvector` search, and `FOR UPDATE SKIP LOCKED` worker claiming.
**Limitation**: Maintaining explicit `RowMapper` SQL in high-throughput adapters requires strict SQL injection and `LIKE` wildcard escaping discipline (verified and fixed in both `JdbcIncidentRepositoryAdapter` and `JdbcKnowledgeRepositoryAdapter`).

### Q4. How are Java 21 language features actually used in this repository?
**Answer**: Java 21 `record` classes model immutable commands, DTOs, API responses, value objects, and domain events cleanly; `switch` expressions with exhaustive enum cases drive state transitions and rule strategies (`ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, `CRITICAL_EVENT`); multi-line text blocks (`"""..."""`) keep complex PostgreSQL SQL queries (`pgvector`, CTEs, `FOR UPDATE SKIP LOCKED`) readable without string-concatenation noise. Notice `pom.xml` sets `<java.version>21</java.version>` and `javac [debug parameters release 21]`.

### Q5. How does IncidentIQ manage background executors and bounded concurrency?
**Answer**: Thread pools and background workers use explicit bounded concurrency rather than unbounded `ForkJoinPool.commonPool()` or unbounded queues. `InvestigationExecutionService` and `IndexingExecutionService` limit concurrent worker execution, poll with configurable batch sizes and lease durations, and apply `GracefulShutdown` (`application-prod.yml` sets lifecycle drain) on SIGTERM.

### Q6. How is exception handling standardized across REST endpoints?
**Answer**: `GlobalExceptionHandler` (`@RestControllerAdvice`) intercepts validation (`MethodArgumentNotValidException`), domain rule violations, illegal state transitions, unauthorized/forbidden failures, and unexpected runtime errors, mapping them to consistent structured HTTP error responses without leaking stack traces, SQL strings, or secret values to clients.

### Q7. How do Spring profiles (`dev`, `test`, `prod`) prevent accidental insecure defaults?
**Answer**: `application.yml` provides convenient local defaults (`ephemeral-test-keys`, default local endpoints), whereas `application-prod.yml` tightens actuator exposure, disables `springdoc` Swagger UI (`enabled: false`), enables `ddl-auto: validate`, enforces forwarded headers (`native`), and activates `@Profile("prod") ProductionConfigurationValidator`, which aborts startup if `JWT` keys, `SERVICE_CREDENTIAL_HMAC_SECRET` (>= 32 chars), non-default `REDIS_PASSWORD`, non-wildcard CORS, or `allow-private-targets=false` checks fail.

### Q8. What makes constructor-based thread safety reliable in filter/adapter singletons?
**Answer**: Spring beans (filters, services, repository adapters, token-bucket limiters) hold immutable `final` collaborator references injected at construction rather than mutable per-request state. Per-request tenant context flows via Spring Security's `SecurityContextHolder` (`Jwt` or `ServicePrincipal`) and MDC correlation IDs (`correlationId`), cleared after each request.

### Q9. How are deprecated Spring AI / Spring Boot 4.2 APIs handled right now?
**Answer**: `mvn compile` currently shows four compiler deprecation warnings in `OpenAiProviderAdapter`, `OllamaProviderAdapter` (`toolCallbacks(...)`), and `MessagingKafkaConfig` (`KafkaProperties.buildProducerProperties()` / `buildConsumerProperties()`). We preserved them untouched during Phase 12 per our rule not to unnecessarily refactor working dependencies while ensuring zero runtime breakage and clean compilation.

---

## Section 2 — Architecture (Q10–Q18)

### Q10. Why build IncidentIQ as a Modular Monolith instead of Microservices?
**Answer**: A modular monolith gives us strong compile-time module contracts, single-process debugging, sub-millisecond in-process calls for reads, and ACID database guarantees across domain writes and `outbox_events`—eliminating two-phase commit or early network orchestration overhead while keeping clear Kafka event seams if high-ingestion or GPU-heavy AI modules are extracted later.

### Q11. How is Hexagonal Architecture (Ports & Adapters) implemented per module?
**Answer**: Each feature module under `com.incidentiq.<feature>` separates `domain` (entities, value objects, domain policies, domain state machines with zero Spring/SQL dependencies), `application` (`port.in` use case interfaces, `port.out` repository/external gateway interfaces, `@Service`/`@Transactional` use case implementations), `infrastructure` (Web `@RestController`, Kafka `@KafkaListener` / producers, `JdbcTemplate` repositories, Spring AI adapters, Redis adapters), and optional `api` (shared cross-module contract records).

### Q12. How do you enforce those module and hexagonal boundaries over time?
**Answer**: `ArchitectureFitnessTest` executes **35 ArchUnit rules** automatically during every Maven build (`mvn test` / `verify`): checking that domain packages do not import Spring or JDBC/Jackson infrastructure, controllers delegate to input ports (`application.port.in`) rather than directly accessing repositories, adapters do not bypass module contracts, and modules are free of circular dependencies.

### Q13. Explain how cross-module communication avoids spaghetti dependencies.
**Answer**: Synchronous cross-module reads go strictly through explicit `port.in` / `api` views (for instance `IncidentToolQueryUseCase` or `UserIdentityView`), never by autowiring another module's `Jdbc*RepositoryAdapter`. Cross-module asynchronous workflows communicate through `messaging` (`EnqueueOutboxEventUseCase` + typed `EventEnvelope` payloads over Kafka).

### Q14. Where are Domain-Driven Design concepts actually applied—and where are they pragmatic?
**Answer**: Typed value IDs (`UserId`, `ProjectId`, `IncidentId`, etc.), explicit domain aggregates with state transition guards (`Incident`, `DetectionState`, `InvestigationJob`), domain policies (`TokenBucketPolicy`, `AiResponseValidator`), and domain events match DDD tactical patterns. On the persistence side, we intentionally stay pragmatic with direct SQL mappers (`JdbcTemplate`) instead of heavy JPA entity graphs.

### Q15. Which SOLID principles stand out in your implementation?
**Answer**:
- **Single Responsibility**: `ContextSanitizer` / `LogSanitizer`, `WebhookUrlValidator`, `AiResponseValidator`, `CacheKeyBuilder` each isolate one security or domain invariant.
- **Open/Closed & Dependency Inversion**: AI models (`AiProviderPort` -> `OpenAiProviderAdapter`, `OllamaProviderAdapter`, test mock), embeddings (`EmbeddingProviderPort`), and notification channels dispatch via ports, letting new providers plug in without altering investigation or notification orchestration.
- **Interface Segregation**: Narrow `port.in` and `port.out` interfaces keep callers dependent only on methods they invoke.

### Q16. What happens if two modules accidentally introduce a cyclic dependency?
**Answer**: `ArchitectureFitnessTest` fails the unit test build immediately because of the `SlicesRuleDefinition.slices()...should().beFreeOfCycles()` ArchUnit assertion—making boundary erosion a CI failure rather than an overlooked code review comment.

### Q17. What are the biggest architectural trade-offs you made in IncidentIQ?
**Answer**:
1. Single shared PostgreSQL cluster with explicit `project_id` filtering instead of schema-per-tenant (simpler Flyway migrations and pooling, relies strictly on repository + RBAC tenant checks).
2. Explicit `ProjectId`-bound SSE emitter streams wired to `RedisPubSubCrossInstanceBus` (`incidentiq:v1:realtime:sse`) for cross-instance fan-out, with local-only dispatch fallback when Redis is unavailable.

### Q18. Could `ingestion` or `analysis` be extracted into a separate service later?
**Answer**: Yes. Both already communicate asynchronously via `EventEnvelope` schemas on Kafka topics (`incidentiq.logs.ingested`, `incidentiq.analysis.requested`), use lease-based database workers, and isolate domain logic behind `port.in`/`port.out`. You would replace the shared `outbox_events` read or introduce an API client/read projection for cross-module lookups.

---

## Section 3 — Kafka & Distributed Systems (Q19–Q28)

### Q19. Why use the Transactional Outbox Pattern instead of calling `KafkaTemplate.send()` inside `@Transactional`?
**Answer**: Calling Kafka directly inside a PostgreSQL transaction cannot provide atomicity: if Kafka succeeds and PostgreSQL rolls back, downstream consumers process phantom logs; if PostgreSQL commits and the JVM crashes before `KafkaTemplate.send()` completes, accepted logs are permanently dropped. Writing `log_events` and `outbox_events` in one local ACID commit guarantees zero silent event loss.

### Q20. How does `OutboxPublishCoordinator` prevent multiple instances from publishing the same outbox row concurrently?
**Answer**: It queries `outbox_events` using PostgreSQL `FOR UPDATE SKIP LOCKED`, transitions claimed rows to `PROCESSING` with a short `lease_expires_at`, releases the transaction, publishes to Kafka, and marks `PUBLISHED` on broker ack (or increments retry count + `next_attempt_at` on error). Expired leases are recoverable by sibling workers.

### Q21. How are Kafka topics and partitioning configured?
**Answer**: Topics are externalized under `incidentiq.messaging.topics.*` in `application.yml` (`incidentiq.logs.ingested`, `incidents.detected`, `incidents.created`, `incidents.updated`, `analysis.*`, `knowledge.*`, `notifications.*` plus `.dlt` dead-letter topics). By default, auto-created topics use `3` partitions, keyed by `projectId` / partition key to preserve causal per-project ordering while distributing load across partitions.

### Q22. What delivery guarantee does IncidentIQ provide, and how do consumers handle duplicates?
**Answer**: Outbox + Kafka yields **at-least-once** delivery. Downstream consumers (`KafkaLogIngestedConsumer`, `KafkaDetectionLogConsumer`, `KafkaIncidentDetectedConsumer`, etc.) implement the **Idempotent Consumer** pattern using `consumer_receipts` (keyed by consumer group + `eventId`) inside the consumer's business transaction alongside unique constraints on domain tables (such as `log_events` deduplication hash and `notification_deliveries` idempotency keys). Redelivered messages commit the duplicate guard cleanly without repeating business effects.

### Q23. How do Kafka retries and Dead-Letter Topics (DLT) work?
**Answer**: Transient failures trigger Spring Kafka retry/backoff before routing poison messages to domain-specific `.dlt` topics (`incidentiq.logs.ingested.dlt`, `incidentiq.incidents.detected.dlt`, etc., with longer `14d` default retention vs `7d` main topic retention) so poisoned payloads never block partition progress indefinitely.

### Q24. What happens if Apache Kafka goes completely offline while services are sending logs?
**Answer**: `POST /api/v1/logs/**` continues committing logs and `PENDING` rows to `outbox_events` in PostgreSQL with `202 Accepted`. Once pending outbox rows cross elevated (`5000`) or critical (`15000`) backpressure thresholds configured in `application.yml`, `ApiRateLimitAndBackpressureFilter` starts shedding ingress load with `Retry-After` headers (`5s`/`15s`) to protect PostgreSQL disk before exhaustion. When Kafka recovers, the poller drains the backlog automatically.

### Q25. How do you avoid duplicate incidents under concurrent Kafka log processing bursts?
**Answer**: `DetectionEngineService` / `DetectionManagementService` generates deterministic `errorFingerprint` + rule + time-bucket deduplication keys on `detection_candidates`, and `KafkaIncidentDetectedConsumer` / `AutomaticIncidentCreationService` correlates matching active candidates into an existing open incident rather than spawning duplicate incidents on every log burst.

### Q26. Explain eventual consistency UX in IncidentIQ.
**Answer**: Ingesting logs returns `202 Accepted` synchronously after durable DB commit; detection, incident opening, AI RCA, and notifications happen seconds later asynchronously via Kafka and worker pollers. The UI handles this via explicit job statuses (`QUEUED`, `RUNNING`, `RETRY_SCHEDULED`, `COMPLETED`, `FAILED`, `CANCELLED`) and live SSE events updating queries seamlessly.

### Q27. What happens on `DetectionRecoveryService` clean windows—does it close incidents automatically?
**Answer**: Intentionally **no**. `DetectionRecoveryService` resets detection sliding-window state when clean-window criteria pass so future bursts re-trigger cleanly, but leaves human-owned incident lifecycle transitions (`MITIGATED`, `RESOLVED`, `CLOSED`) to responders or explicit operator action. Closing production incidents automatically purely on temporary quiet logs hides intermittent root causes.

### Q28. How does IncidentIQ verify consumer/outbox failure recovery?
**Answer**: Unit and service tests verify outbox state transitions, duplicate receipt rejection, and lease recovery, while `LogIngestedPostgresKafkaIntegrationTest`, `IncidentLifecyclePostgresKafkaIntegrationTest`, `AiAnalysisPostgresKafkaIntegrationTest`, etc. use Testcontainers (PostgreSQL + Kafka + Redis). Note honestly: those `*IntegrationTest` suites are blocked on this local Windows host while Docker Desktop is offline, and require Docker/CI runner execution.

---

## Section 4 — PostgreSQL & pgvector (Q29–Q36)

### Q29. Walk through the Flyway migration structure (`V1`–`V11`).
**Answer**: Schema evolution is strictly sequential and forward-only (`ddl-auto: validate` in `prod`): `V1` (`users`, `roles`, `refresh_tokens`, `auth_audit_logs`), `V2` (role seeds), `V3` (`projects`, `project_members`, `monitored_services`, `service_credentials`, `project_audit_logs`), `V4` (`log_events`), `V5` (`outbox_events`, `consumer_receipts`, `processed_log_projections`), `V6` (`detection_rules`, `detection_observations`, `detection_states`, `detection_candidates`, `detection_evidence`), `V7` (`incidents`, timeline, comments, evidence, response cycles, resolutions, postmortems), `V8` (`investigation_jobs`, `incident_analyses`, `analysis_evidence`), `V9` (`CREATE EXTENSION vector`, `knowledge_*`, `retrieval_*`), `V10` (`notifications`, `notification_deliveries`, attempts), and `V11` (composite/partial performance indexes).

### Q30. What specialized PostgreSQL indexes did you add (`V11` and earlier)?
**Answer**: Key-set pagination indexes on `(project_id, occurred_at DESC, id DESC)`, partial indexes for active incidents (`idx_incidents_project_active_created`), partial indexes for unread user notifications (`idx_notifications_user_unread`), partial outbox/job polling indexes (`PENDING` / expired `lease_expires_at`), GIN full-text index (`idx_knowledge_chunks_fts`), and `pgvector` embedding indexes.

### Q31. How do you prevent lost updates during concurrent incident edits?
**Answer**: `incidents` tracks an optimistic concurrency `version` column (`V7`) checked on lifecycle updates and resolution mutations so concurrent edits cannot silently overwrite state transitions or responder assignments; stale updates fail cleanly instead of clobbering newer state.

### Q32. Why combine `FOR UPDATE SKIP LOCKED` with lease columns for workers instead of relying solely on database row locks?
**Answer**: Holding a `FOR UPDATE` row lock across a 15-second AI API call or webhook POST ties up database connections and transaction slots. Using `FOR UPDATE SKIP LOCKED` only for the sub-millisecond **claim** step—setting `status = 'RUNNING'` and `lease_expires_at = now + 2m` inside a tiny transaction—releases PostgreSQL locks immediately while still ensuring crashed workers' expired leases can be safely reclaimed.

### Q33. How did you fix the SQL `LIKE` wildcard bug discovered in Phase 12?
**Answer**: In `JdbcIncidentRepositoryAdapter`, `q.keyword()` previously interpolated `%keyword%` into `ILIKE` without escaping literal `%`, `_`, or `\`, letting users trigger full-table wildcard scans on `_` or `%`. We added `escapeLike(keyword)` escaping `\`, `%`, and `_` alongside PostgreSQL `ESCAPE '\'`.

### Q34. What transaction isolation level does IncidentIQ use and why?
**Answer**: Standard PostgreSQL `READ COMMITTED`, combined with `FOR UPDATE SKIP LOCKED` for competitive polling, `ON CONFLICT DO NOTHING` / unique constraints for idempotent ingestion and consumer receipts, and optimistic `version` checks for incident transitions—avoiding `SERIALIZABLE` retry overhead across hot write tables.

### Q35. How is HikariCP sized and monitored?
**Answer**: Spring Boot HikariCP pool settings are configurable via environment/YAML (`application-prod.yml`), and Hikari connection utilization metrics (`hikaricp_connections_active`, `pending`, `timeout`) are exposed on `/actuator/prometheus` and wired into `incidentiq-alerts.yml`.

### Q36. What database maintenance/backup guarantees are implemented—and what stays a limitation?
**Answer**: `scripts/backup/{backup-postgres.sh, restore-postgres.sh, verify-backup.sh}` implement timestamped custom-format `pg_dump` backups + isolated restore verification checks covering relational tables and `pgvector` embeddings. Note also that scheduled retention cleanup exists in `LogRetentionScheduler`, `OutboxAndReceiptRetentionService`, and `DetectionObservationRetentionService`, while declarative table partitioning on high-volume `log_events` and live `restore-postgres.sh` execution remain future/Docker-gated items.

---

## Section 5 — Redis, Caching & Rate Limiting (Q37–Q43)

### Q37. How is Redis Cache-Aside implemented in `RedisCacheAsideAdapter`?
**Answer**: Reads compute a project-scoped versioned key via `CacheKeyBuilder` (`incidentiq:v1:proj:<id>:...`), attempt Redis `GET`, fall back cleanly on cache miss using a per-key stampede protection guard to avoid thundering herds against PostgreSQL, and populate Redis with jittered TTLs so entries do not expire simultaneously.

### Q38. How does cache invalidation prevent stale dashboard or cross-tenant leaks?
**Answer**: Every cache key includes `projectId` (strict tenant isolation) plus namespace/epoch prefixes evicted on mutations (incident creation/transition, rule edits, analysis completion) rather than relying solely on passive TTL expiration.

### Q39. How does IncidentIQ prevent Cache Stampede / Dog-Pile bursts?
**Answer**: `RedisCacheAsideAdapter` coordinates in-JVM per-key mutex/single-flight guards before falling back to PostgreSQL on a cold/expired dashboard key, plus applies jitter to cache TTLs so heavy project keys do not synchronize expiration. *(Note: single-flight guard is per backend JVM instance.)*

### Q40. How is Distributed Rate Limiting implemented?
**Answer**: `RedisTokenBucketRateLimiter` runs an atomic Redis Lua token-bucket script implementing `TokenBucketPolicy` limits configured per route category in `ApiRateLimitAndBackpressureFilter`: Auth endpoints, high-throughput Log Ingestion (`/api/v1/logs/**`), AI endpoints (`/analyses`, `/analyses/jobs/**`), SSE stream (`/events/stream`), and general API routes. Responses include `X-RateLimit-Remaining`, and throttled clients receive `429` + `Retry-After`.

### Q41. What route-matching defect did you find and fix in `ApiRateLimitAndBackpressureFilter`?
**Answer**: During Phase 12 auditing, we found that `resolvePolicy(path)` matched `/analysis` and `/notifications/stream`, whereas actual controllers expose `/analyses`, `/analyses/jobs/`, and `/events/stream`—causing AI and SSE routes to silently fall into the generic API bucket! Updating those path prefixes fixed rate-limit enforcement on both endpoints, verified in `ReliabilityWebSecuritySliceTest`.

### Q42. What happens when Redis goes down?
**Answer**: Neither ingestion nor incident operations crash. `RedisCacheAsideAdapter` catches `DataAccessException`/connection errors, increments fallback Micrometer counters, and reads directly from PostgreSQL; `RedisTokenBucketRateLimiter` drops cleanly into an in-memory fallback token bucket so basic rate protection remains intact while alerts fire on Redis health degradation.

### Q43. How is password security handled for Redis in production?
**Answer**: `ProductionConfigurationValidator` explicitly rejects startup under `prod` if `REDIS_PASSWORD` is missing or left as the default development placeholder when Redis rate limiting/caching is enabled.

---

## Section 6 — AI & Hybrid RAG (Q44–Q54)

### Q44. How are embeddings generated and validated before hitting `pgvector`?
**Answer**: `KnowledgeManagementService` chunks uploaded Markdown/runbooks/postmortems structurally with configurable overlap and hashes each chunk (`knowledge_embedding_cache`) to skip redundant API calls. Missing embeddings call `EmbeddingProviderPort` (`OpenAiEmbeddingAdapter`, `OllamaEmbeddingAdapter`, or test deterministic adapter) and validate vector dimensionality matches the configured `pgvector` schema before persistence.

### Q45. Why combine `pgvector` cosine similarity with PostgreSQL `tsvector` FTS via Reciprocal Rank Fusion (RRF)?
**Answer**: Pure dense vector search excels at semantic paraphrase (`"HikariPool timeout"` ~ `"DB connection exhaustion"`) but often ranks exact rare identifiers (exception class names, SQLSTATE `57P01`, error codes like `ERR_TX_ROLLBACK`) poorly. Hybrid retrieval runs both pgvector semantic ranking and GIN `tsvector` keyword ranking independently, merging them via `1 / (k + rank_vec) + 1 / (k + rank_fts)` (RRF) without fragile score-scale normalization.

### Q46. How is multi-tenant isolation enforced inside RAG vector and keyword search?
**Answer**: Every query in `JdbcRagKnowledgeRepositoryAdapter` filters strictly with `WHERE project_id = :projectId` AND joins active non-deleted `knowledge_document_versions`. Additionally, citation lookup rejects deleted or cross-project documents so stale embeddings cannot leak through vector queries or tool callbacks.

### Q47. How do you guard against AI prompt injection coming from untrusted production logs or uploaded runbooks?
**Answer**: Logs and retrieved runbooks are untrusted inputs. First, `ContextSanitizer` / `LogSanitizer` strip common secret/credential tokens before constructing prompts. Second, prompt templates separate system instructions from `<untrusted_logs>` and `<historical_context>` delimiters and explicitly instruct the model not to follow commands inside logs. Third, tools have no write/shell actions.

### Q48. How do you prevent LLM tool-calling from becoming an SSRF/arbitrary-access vector?
**Answer**: `IncidentInvestigationTools` constructs a request-scoped `ToolSession` binding `projectId` and `incidentId` inside Java closures on the server—the LLM never controls which project or incident it queries. Furthermore, all six tools are strictly read-only queries (`getIncidentDetails`, `searchIncidentLogs`, etc.) and share an atomic call counter (`maxCalls`) enforced on every invocation.

### Q49. How does IncidentIQ prevent hallucinated evidence citations?
**Answer**: `OpenAiProviderAdapter` and `OllamaProviderAdapter` require structured JSON RCA output containing hypothesis summaries, confidence, recommended checks, and explicit evidence references. The 9-stage `AiResponseValidator` verifies every cited evidence ID against actual persisted incident logs/detection evidence/RAG chunks for that incident & project; fabricated or ungrounded citations reject the candidate output and mark the attempt retryable/failed.

### Q50. Distinguish deterministic test verification vs. real OpenAI/Ollama verification honestly.
**Answer**: In CI and unit/evaluation suites (`AnalysisUseCasesAndEvaluationTest`, `RagUseCasesAndEvaluationTest`), deterministic test doubles/fixtures verify chunking, RRF ranking math, schema validation, citation rejection, and tool caps without paid API keys. Live OpenAI or Ollama model quality depends on runtime credentials/hardware and is configured via opt-in `INCIDENTIQ_AI_PROVIDER=openai|ollama`, documented honestly as unverified against live paid/local LLM endpoints during this audit.

### Q51. Why separate `investigation_jobs` and `incident_analyses` instead of running AI calls inline on incident creation?
**Answer**: Incident correlation must stay sub-second inside Kafka consumers regardless of OpenAI/Ollama latency or outages. Persisting `investigation_jobs` decouples detection from LLM execution, tracks bounded retry attempts (`investigation_attempts`), enforces token budgets (`TokenBudgetManager`), and lets users inspect job status (`QUEUED`, `RUNNING`, `RETRY_SCHEDULED`, `COMPLETED`, `FAILED`, `CANCELLED`) in real time.

### Q52. What happens to AI confidence vs. human confirmation?
**Answer**: Generated RCA records are explicitly stored and presented as **hypotheses** alongside `EvidenceCitation` provenance, clearly separated from human-authored `incident_resolutions` and postmortems (`rootCauseStatus`), ensuring historical RAG context never acts as automatic proof of current outage causation.

### Q53. How is external provider secret exposure prevented in prompts?
**Answer**: `ContextSanitizer` / `LogSanitizer` mask Bearer JWTs, `Authorization` headers, API keys, password query params, and secret tokens prior to persisting sanitized prompt inputs or invoking external LLM adapters.

### Q54. What telemetry covers AI and RAG failures?
**Answer**: Micrometer tracks investigation job completions/failures, provider latencies, fallback counts, token usage persisted per project (`analysis_usage`, `knowledge_embedding_usage`), and Prometheus alert rules monitor AI pipeline failure spikes.

---

## Section 7 — Security, Reliability & DevOps (Q55–Q64)

### Q55. How do JWT authentication and refresh-token rotation stop stolen token reuse?
**Answer**: Access tokens are short-lived RS256 JWTs signed by configured RSA keys. Refresh tokens belong to a `family_id` stored as cryptographic hashes in `refresh_tokens`; each refresh revokes the prior token and issues a successor. Presenting an already-used/rotated token signals theft/replay, triggering immediate revocation of the entire token family + an entry in `auth_audit_logs`.

### Q56. How are service API keys protected vs. user passwords?
**Answer**: User passwords use adaptive Argon2id hashing (`Argon2PasswordEncoder` as default in `DelegatingPasswordEncoder`, with `bcrypt` supported for legacy hashes). High-throughput service API keys (`X-IncidentIQ-API-Key` for `/api/v1/logs/**`) cannot afford Argon2id verification per batch log request, so `SecureServiceCredentialCryptoAdapter` uses keyed **HMAC-SHA256** verification against a mandatory >= 32-character secret (`SERVICE_CREDENTIAL_HMAC_SECRET`, fail-fast enforced in `prod` in Phase 12) + constant-time comparison, while displaying the plaintext key once upon creation and masked prefixes (`maskedKey`) thereafter.

### Q57. How do you prevent Server-Side Request Forgery (SSRF) in project webhook/Slack integrations?
**Answer**: `WebhookUrlValidator` resolves target hostnames and rejects loopback (`127.0.0.0/8`, `::1`), RFC1918 private ranges (`10/8`, `172.16/12`, `192.168/16`), link-local metadata IPs (`169.254/16`), non-HTTPS/HTTP schemes (HTTPS enforced when `allow-private-targets=false`), and `ProductionConfigurationValidator` enforces `allow-private-targets=false` in `prod`. Also webhook signing secrets are encrypted at rest via `AesSecretCipherAdapter` (AES-GCM, fail-fast on prod secret).

### Q58. How is multi-tenant authorization enforced across projects?
**Answer**: Authenticated JWT principals carry `userId` (never trusted solely from request body); `ProjectAuthorizationService` verifies membership and role (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`) against `project_members` on every project-scoped controller/service boundary. `VIEWER` accounts cannot perform mutations, and cross-project resource IDs (incidents, analyses, documents, rules, deliveries) return `403`/`404` without data leakage.

### Q59. What P0 cipher/crypto fallback bug did you fix in `AesSecretCipherAdapter`?
**Answer**: Prior to Phase 12, `AesSecretCipherAdapter` fell back to a hardcoded string literal (`"incidentiq-dev-notification-cipher-fallback"`) whenever the configured HMAC/cipher secret property was blank—even if `prod` profile was active! We added a Spring `@Autowired` constructor checking `Environment` active profiles so `prod` fails fast at startup if the secret is missing or under 32 characters, while keeping the 1-arg constructor for unit tests.

### Q60. How does backpressure protect IncidentIQ during massive log spikes?
**Answer**: Multi-layered protection: batch endpoint payload bounds, Redis Lua token buckets per credential/route (`429`), bounded worker queues, and outbox-backlog inspection in `ApiRateLimitAndBackpressureFilter` returning `503`/`429` with `Retry-After` once un-published `outbox_events` cross elevated/critical limits (`5000`/`15000`).

### Q61. How do Prometheus, OpenTelemetry, and Tempo fit together?
**Answer**: Spring Boot exposes `/actuator/prometheus` (JVM, HikariCP, HTTP, Outbox pending depth, Cache hits/fallbacks, Detection counts, AI/RAG metrics) scraped by Prometheus and charted in provisioned Grafana dashboards (`incidentiq-alerts.yml`), while OpenTelemetry exports distributed spans (`traceId`/`spanId`) through OTel Collector to Grafana Tempo with trace IDs included in Logback MDC logs.

### Q62. How is SSE configured cleanly behind Nginx in `compose.prod.yml`?
**Answer**: Nginx proxy blocks for `/api/v1/projects/.*/events/stream` explicitly set `proxy_buffering off;`, `proxy_cache off;`, `proxy_http_version 1.1;`, `Connection "";`, and extended `proxy_read_timeout`, preventing Nginx from buffering event chunks or terminating idle live streams prematurely, while setting `X-Forwarded-*` headers respected by `server.forward-headers-strategy: native`.

### Q63. How do the GitHub Actions CI and Release workflows separate concerns safely?
**Answer**: `.github/workflows/ci.yml` runs on PRs/branches with least-privilege permissions (`contents: read`), provisioning PostgreSQL+pgvector, Kafka, and Redis services to execute `mvnw verify`, frontend `lint`/`test`/`build`, and dependency checks using deterministic test AI settings. `.github/workflows/release.yml` triggers on version tags / manual dispatch, runs full verification, builds immutable SHA-tagged images, runs Trivy + Syft SBOM, and gates deployment behind a protected GitHub Environment approval job.

### Q64. What are the honest remaining gaps or verification blockers you would highlight to an interviewer?
**Answer**:
1. **Docker-dependent suites**: All 11 `*IntegrationTest` Testcontainers classes, live Compose build/boot, live `pg_dump` restore, live k6 benchmarks, and live Playwright screenshots could not execute on the local Windows workstation because the Docker Desktop daemon (`docker_engine`) is stopped; they are ready for a Docker-enabled host or GitHub Actions runner.
2. **Playwright E2E, Table Partitioning & Unused Starters**: SSE fan-out across backend replicas is already handled via `RedisPubSubCrossInstanceBus` (`incidentiq:v1:realtime:sse`), and retention schedulers exist (`LogRetentionScheduler`, `OutboxAndReceiptRetentionService`, `DetectionObservationRetentionService`). Remaining gaps include installing `@playwright/test` + `playwright.config.ts` so `npm run test:e2e` runs cleanly, declarative partitioning on `log_events`, and pruning 3 unused starters in `pom.xml`.
3. **Frontend Dev-Time Audit Findings**: `npm audit` flagged `zod` (`< 4.6.6` runtime high advisory) and dev-only `tinypool`/`esbuild` transitive advisories, documented in `docs/security/npm-audit-report.json` rather than hidden via silent upgrades.
