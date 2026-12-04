# ADR-0001: Adopt Modular Monolith Architecture

- **Status**: Accepted
- **Date**: 2026-12-03

## Context

IncidentIQ encompasses multiple distinct domains: authentication, user management, project and service registration, log ingestion, incident detection, incident lifecycle management, AI root cause analysis, RAG retrieval, notifications, and auditing. Decomposing these into distributed microservices on day one introduces network latency, distributed transaction complexity, CI/CD overhead, and premature service boundary lock-in.

## Decision

Structure IncidentIQ as a **Modular Monolith** inside a single Spring Boot 4.2.0 / Java 21 Maven application:

- Organize code by feature/domain under `com.incidentiq.<module>`.
- Prohibit cross-module direct repository or JPA entity access.
- Allow cross-module interaction only via explicit inbound/outbound ports or domain/integration events.
- Enforce module boundaries continuously with automated **ArchUnit** tests (planned in `src/test/java/com/incidentiq/architecture/`).

## Consequences

- **Positive**: Single deployable unit, fast local developer feedback, strong ACID transactions within a module, and low operational complexity during early phases.
- **Trade-offs**: Requires architectural discipline and ArchUnit guardrails to prevent accidental coupling across module internals.
- **Future Optionality**: High-throughput or independently scaling modules (e.g., `ingestion`, `detection`, or `analysis`) can be extracted into standalone services later with minimal refactoring because boundaries and asynchronous event contracts already exist.
