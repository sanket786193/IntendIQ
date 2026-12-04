# IncidentIQ System Architecture

## 1. Overview

IncidentIQ is an AI-powered production incident management platform built with **Java 21** and **Spring Boot 4.2.0**. It is designed to ingest application logs and operational events, correlate anomalies into actionable incidents, manage the incident lifecycle, perform AI-assisted root cause analysis grounded in historical incident/runbook knowledge (RAG), deliver real-time alerts, and record an immutable audit trail.

> [!IMPORTANT]
> **Implementation Status (Phase 1 — Scaffolding & Architecture Foundation)**
> Currently implemented: Maven configuration (`pom.xml`), root application bootstrap (`IncidentIqApplication`), modular package structure under `com.incidentiq.*`, YAML profile skeleton (`application.yml`, `application-dev.yml`, `application-prod.yml`, `application-test.yml`), PostgreSQL Docker Compose baseline (`compose.yml`), and CI compile workflow.
> **Planned (Not Yet Implemented)**: Domain models, REST controllers, JPA entities, Flyway SQL migrations, Spring Security JWT filters, Apache Kafka producers/consumers, Redis caching, Spring AI orchestration, and pgvector RAG pipelines.

---

## 2. Architectural Style

IncidentIQ combines three complementary architectural styles:

1. **Modular Monolith**: All business capabilities are deployed as a single Spring Boot artifact, organized by business domain under `com.incidentiq.<module>`. Module internals are strictly encapsulated.
2. **Hexagonal Architecture (Ports & Adapters)**: Each business module separates `domain`, `application`, and `infrastructure` so core business rules stay independent of Spring MVC, JPA, Kafka, Redis, and LLM SDKs.
3. **Event-Driven Architecture (Planned)**: Cross-module workflows (ingestion -> detection -> incident -> analysis/notification/audit) communicate via domain events and Apache Kafka backed by a Transactional Outbox.

### High-Level System Flow (Planned Target State)

```mermaid
flowchart LR
    Client["Client Apps / Webhooks"] -->|"REST / HTTPS"| Security["security & auth"]
    LogSources["Monitored Services"] -->|"Logs & Events"| Ingestion["ingestion"]
    Ingestion -->|"Ingested Events (Kafka - Planned)"| Detection["detection"]
    Detection -->|"Incident Triggered (Kafka - Planned)"| Incident["incident"]
    Incident -->|"Lifecycle Events (Kafka - Planned)"| Analysis["analysis"]
    Incident -->|"Lifecycle Events (Kafka - Planned)"| Notification["notification"]
    Incident -->|"Resolved Incident Indexing"| RAG["rag"]
    Analysis -->|"Context Query"| RAG
    Analysis -->|"LLM Port"| LLM["Spring AI (Ollama / OpenAI)"]
    RAG -->|"Vector Search"| PgVector["PostgreSQL + pgvector"]
    Incident -->|"Audit Events"| Audit["audit"]
    Notification -->|"Slack / Email / WebSocket"| Channels["External Channels"]
```

---

## 3. Technology Stack Status

| Layer | Planned Stack | Current `pom.xml` / Infra Status |
|---|---|---|
| Runtime | Java 21, Spring Boot 4.2.0, Maven | Configured in `pom.xml` and `Dockerfile` |
| Persistence & Migrations | PostgreSQL, Spring Data JPA, Flyway | Starters in `pom.xml`; `compose.yml` runs PostgreSQL (`postgres:16-alpine`); migrations deferred to Phase 2 |
| Security | Spring Security, OAuth2 Client/Resource Server, JWT | Starters in `pom.xml`; security config & filters deferred |
| Event Streaming | Apache Kafka + Transactional Outbox | Package structure (`messaging`) prepared; `spring-kafka` dependency and broker deferred to later phase |
| Caching | Redis | `spring-boot-starter-data-redis` in `pom.xml`; Redis container & caching logic deferred |
| AI & RAG | Spring AI (`2.1.0`), Ollama/OpenAI, MCP Client, pgvector | Model & MCP starters in `pom.xml`; pgvector starter & RAG pipelines deferred |
| Observability | Actuator, Micrometer Prometheus, OpenTelemetry | Starters in `pom.xml`; `/actuator/health,info,prometheus` configured |
| Testing | JUnit 5, Testcontainers, ArchUnit | Testcontainers starter harness present; ArchUnit & behavioral tests planned |

---

## 4. Key Non-Functional Design Goals

- **Zero Framework Leakage into Domain**: `domain` packages compile without Spring, Jakarta Persistence, Kafka, or AI imports.
- **Explicit Boundaries**: No module imports another module's JPA entities or repositories; cross-module reads use explicit inbound/outbound ports or domain events.
- **Incremental Evolvability**: Starting as a Modular Monolith enables ACID consistency and fast iteration while keeping future extraction of high-throughput modules (such as `ingestion` or `analysis`) viable.
