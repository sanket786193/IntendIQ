# IncidentIQ — Resume & Portfolio Descriptions

> **Scope Note**: IncidentIQ is a **personal portfolio project** (not commercial work experience). Every technology, design pattern, and capability listed below is grounded directly in implemented source code inside this repository.

## 1. Project Title & One-Line Description

- **Project Title**: **IncidentIQ — AI-Powered Production Incident Management Platform**
- **One-Line Description**: Modular monolith incident intelligence platform built with Java 21, Spring Boot, Kafka, PostgreSQL/pgvector, Redis, Spring AI, and React/TypeScript for high-throughput log ingestion, automated incident detection, and evidence-grounded AI root cause analysis.

## 2. Verified Technology Stack

- **Backend**: Java 21, Spring Boot 4.2, Spring Security (RS256 JWT + Service Credential Auth), Spring Data JPA / `JdbcTemplate`, Flyway (`V1`–`V11`), Spring AI 2.1 (OpenAI & Ollama adapters), Micrometer, OpenTelemetry, ArchUnit
- **Data & Messaging**: PostgreSQL 16 + `pgvector` (semantic + `tsvector` hybrid search), Apache Kafka (Transactional Outbox + Idempotent Consumers + DLT), Redis 7 (Cache-Aside + Lua Token Bucket Rate Limiting)
- **Frontend**: React 18, TypeScript, Vite, TanStack Query, Tailwind CSS, Recharts, Bearer SSE client, Public Landing/Docs Portal & Isolated Interactive Demo Sandbox
- **Testing & Tooling**: JUnit 5, Mockito, AssertJ, ArchUnit (35 rules; 182 passing unit/slice/demo tests), Vitest (30 passing tests), Testcontainers (`12` IT suites; requires Docker daemon), Playwright E2E spec, k6 load test scripts, JaCoCo, SpringDoc OpenAPI 3.1
- **Deployment & CI/CD**: Multi-stage Dockerfiles, Docker Compose (`compose.yml` + `compose.prod.yml`), Nginx reverse proxy with TLS/SSE config, Prometheus + Grafana + OpenTelemetry Collector + Tempo, GitHub Actions CI/CD workflows

## 3. Three Concise Resume Bullets

- **Architected and built a Java 21 / Spring Boot modular monolith** using Hexagonal Architecture and Package-by-Feature boundaries (verified by 35 ArchUnit rules) for high-throughput log ingestion, sliding-window incident detection, and full incident lifecycle management.
- **Implemented reliable event-driven processing** combining PostgreSQL Transactional Outbox (`FOR UPDATE SKIP LOCKED`), Kafka partitioned topics, consumer idempotency (`consumer_receipts`), and Redis-backed Lua token-bucket rate limiting with automatic PostgreSQL fallback.
- **Structured RCA & Tool Safety**: 9-stage `AiResponseValidator` rejecting fabricated evidence IDs, read-only scoped `IncidentInvestigationTools` with `maxCalls` cap, `ContextSanitizer` / `LogSanitizer`, and `LogRetentionScheduler` / `OutboxAndReceiptRetentionService`.

## 4. Five Detailed Resume Bullets

- **Hexagonal Modular Monolith & Security**: Designed and implemented 13 feature modules (`auth`, `user`, `project`, `service`, `audit`, `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, `dashboard`) enforced by 35 ArchUnit tests, pairing RS256 JWT refresh-token rotation (with family reuse revocation) and HMAC-SHA256 service API keys with multi-tenant project RBAC (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`).
- **Atomic Ingestion & Reliable Kafka Delivery**: Built idempotent batch log ingestion with payload normalization, secret redaction, and SHA-256 deduplication writing atomically to PostgreSQL (`log_events` + `outbox_events`), backed by lease-based outbox polling (`OutboxPublishCoordinator`), partitioned Kafka publishing, `consumer_receipts` deduplication, and dead-letter topics.
- **Automated Detection & Incident Lifecycle**: Implemented configurable sliding-window, error-rate spike, and consecutive-failure detection strategies with deterministic fingerprinting, time-bucketed candidate deduplication, optimistic locking on incidents, full timeline/postmortem tracking, and clean-window state recovery.
- **Grounded AI & Hybrid pgvector RAG**: Integrated Spring AI (`OpenAiProviderAdapter`, `OllamaProviderAdapter`) and PostgreSQL `pgvector` embeddings using structural Markdown chunking (`HeadingAwareChunker`), Reciprocal Rank Fusion (RRF), scoped read-only `IncidentInvestigationTools` with strict call caps, and 9-stage `AiResponseValidator` to reject fabricated citations.
- **Operational Resilience, Frontend & Delivery Tooling**: Implemented project-isolated Redis Cache-Aside with stampede guards, Lua token-bucket rate limiting, graceful degradation on Redis/Kafka/AI failure, Prometheus/OpenTelemetry instrumentation, React 18 real-time SSE dashboard, production Docker/Nginx Compose manifests, and GitHub Actions CI/CD workflows.

## 5. ATS-Friendly Technical Keywords

`Java 21` · `Spring Boot` · `Spring Security` · `Spring AI` · `Modular Monolith` · `Hexagonal Architecture` · `Domain-Driven Design` · `Event-Driven Architecture` · `Apache Kafka` · `Transactional Outbox Pattern` · `Idempotent Consumer` · `PostgreSQL` · `pgvector` · `Flyway` · `Redis` · `Distributed Rate Limiting` · `RAG (Retrieval-Augmented Generation)` · `Hybrid Search` · `Reciprocal Rank Fusion` · `JWT Authentication` · `RBAC` · `Server-Sent Events (SSE)` · `ArchUnit` · `JUnit 5` · `Testcontainers` · `Prometheus` · `OpenTelemetry` · `Grafana` · `Docker` · `Nginx` · `GitHub Actions` · `React` · `TypeScript`

## 6. GitHub Repository Description (Short)

> AI-powered production incident management platform built as a Java 21 / Spring Boot Hexagonal Modular Monolith with Kafka Transactional Outbox, PostgreSQL pgvector RAG, Redis rate limiting, Spring AI grounded RCA, and a React + TypeScript real-time dashboard.

## 7. Portfolio Website Project Summary

**IncidentIQ** explores how a small engineering team can get microservice-grade operational reliability without distributed deployment overhead early on. Services send structured logs over authenticated API keys; IncidentIQ atomically persists deduplicated logs and outbox events in PostgreSQL, evaluates sliding-window detection rules asynchronously via Apache Kafka, correlates bursts into tracked incidents, and schedules lease-backed AI investigation jobs powered by hybrid `pgvector` + full-text RAG over historical postmortems and runbooks. To prevent AI hallucinations and prompt injection from corrupting incident workflows, tools are read-only and call-capped, context logs are scrubbed for secrets, and every cited evidence ID is validated against persisted incident logs and knowledge chunks before an analysis job can succeed.
