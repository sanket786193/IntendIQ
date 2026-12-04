# IncidentIQ — AI-Powered Production Incident Management Platform

IncidentIQ is a backend platform built with **Java 21** and **Spring Boot 4.2.0** for log/event ingestion, incident detection and lifecycle management, AI-assisted root cause analysis, RAG-based historical incident retrieval, real-time notifications, and audit logging.

> **Current Stage: Phase 1 — Project Scaffolding and Architecture Foundation**
> Only the modular monolith package layout, Spring Boot entry point, configuration structure, PostgreSQL Compose baseline, and architectural documentation are established. Business logic, security filters, Kafka streaming, Redis caching, Flyway schemas, and AI/RAG pipelines are scheduled for subsequent phases.

## Architecture Overview

- **Modular Monolith**: Cohesive business modules under `com.incidentiq.<module>` with strict module boundaries and no cross-module repository/entity coupling.
- **Hexagonal Architecture (Ports & Adapters)**: Each business module separates `domain`, `application`, and `infrastructure` layers so core business rules remain independent of Spring MVC, JPA, Kafka, Redis, and LLM providers.
- **Event-Driven Communication**: Modules integrate asynchronously via domain events and (in later phases) Apache Kafka with Transactional Outbox reliability.

See [docs/architecture/system-architecture.md](docs/architecture/system-architecture.md) and [docs/development-status.md](docs/development-status.md) for details.

## Technology Stack

- **Language & Framework**: Java 21, Spring Boot 4.2.0, Maven
- **Data & Migrations**: PostgreSQL, Spring Data JPA, Flyway
- **Security**: Spring Security, OAuth2 Client / Resource Server
- **Async & Caching (Planned)**: Apache Kafka, Redis
- **AI & Retrieval (Planned)**: Spring AI (`2.1.0`), Ollama / OpenAI, pgvector
- **Testing & Ops**: JUnit 5, Testcontainers, Docker, GitHub Actions

## Local Setup (Phase 1)

1. Copy environment template:
   ```bash
   cp .env.example .env
   ```
2. Start PostgreSQL:
   ```bash
   docker compose up -d
   ```
3. Verify compilation:
   ```bash
   ./mvnw test-compile
   ```
