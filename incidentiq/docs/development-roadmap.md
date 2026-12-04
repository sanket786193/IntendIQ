# IncidentIQ Development Roadmap

## Phase 1 — Project Scaffolding & Architecture Foundation (Current)
- Establish Modular Monolith & Hexagonal Architecture package structure under `com.incidentiq`.
- Align Spring Boot entry point (`IncidentIqApplication`), YAML configuration profiles (`application.yml`, `application-dev.yml`, `application-prod.yml`, `application-test.yml`), and PostgreSQL Docker Compose baseline (`compose.yml`).
- Author architecture docs, ADRs, API/database conventions, and mirrored test directory structure.
- Verify Maven compilation via `./mvnw test-compile`.

## Phase 2 — Common Foundations, Security & Core Entities (Planned)
- Implement `common` error handling (`ProblemDetail`), response wrappers, and base exceptions.
- Author initial Flyway migrations (`V1__...`) for `user`, `auth`, `project`, `service`, and `incident`.
- Implement `user`, `auth`, and `security` (JWT authentication, registration, login, role-based access).
- Implement `project` and `service` registration with API key management.
- Add ArchUnit boundary tests in `src/test/java/com/incidentiq/architecture/`.

## Phase 3 — Incident Lifecycle & Audit Trail (Planned)
- Implement `incident` aggregate, state machine (`OPEN -> ACKNOWLEDGED -> INVESTIGATING -> MITIGATED -> RESOLVED -> CLOSED`), JPA persistence, and REST APIs.
- Implement `audit` append-only event recording and query endpoints.
- Add unit and Testcontainers PostgreSQL integration tests.

## Phase 4 — Ingestion, Detection & Event-Driven Kafka Pipeline (Planned)
- Add `spring-kafka` and Kafka/Redis containers to Docker Compose and Testcontainers.
- Implement `messaging` Transactional Outbox + Kafka producer/consumer infrastructure.
- Implement `ingestion` log/webhook endpoints and `detection` correlation/deduplication (with Redis sliding windows).
- Implement `notification` delivery channels (Slack, Email, Webhook, WebSocket).

## Phase 5 — Spring AI, pgvector RAG & Production Hardening (Planned)
- Enable `pgvector` and Spring AI RAG ingestion/retrieval in `rag`.
- Implement `analysis` AI root cause analysis workflows with prompt templates in `src/main/resources/prompts/`.
- Add LLM evaluation tests, OpenTelemetry/Prometheus observability tuning, and CI test execution.
