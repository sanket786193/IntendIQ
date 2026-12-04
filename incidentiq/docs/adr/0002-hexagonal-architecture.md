# ADR-0002: Adopt Hexagonal Architecture Within Business Modules

- **Status**: Accepted
- **Date**: 2026-12-03

## Context

IncidentIQ integrates with multiple external and rapidly evolving technologies: PostgreSQL/Spring Data JPA, Apache Kafka, Redis, Spring Security/OAuth2, Spring AI (`2.1.0`), Ollama/OpenAI, pgvector, and external notification providers. Embedding framework annotations (`@Entity`, `@RestController`, `@KafkaListener`, `ChatClient`) directly into business rules couples core domain invariants to infrastructure details and slows down unit testing.

## Decision

Apply **Hexagonal Architecture (Ports and Adapters)** inside each business module (`auth`, `user`, `project`, `service`, `ingestion`, `detection`, `incident`, `analysis`, `rag`, `notification`, `audit`):

- `domain`: Pure Java models, domain events, domain exceptions, and domain services with zero framework dependencies.
- `application`: Inbound use-case ports (`port.in`), outbound capability ports (`port.out`), and use-case implementations (`usecase`).
- `infrastructure`: Web controllers/DTOs (`web`), JPA entities/repositories/mappers (`persistence`), Kafka adapters (`messaging`), Spring wiring (`config`), and specialized outbound adapters (`ai`, `vectorstore`, `channel`).

Dependencies strictly point inward: `infrastructure -> application -> domain`.

## Consequences

- **Positive**: Domain and use-case logic can be unit-tested in milliseconds without Spring context or Docker containers; external providers (e.g., Ollama vs. OpenAI, in-memory vs. Kafka/pgvector) can be swapped behind outbound ports.
- **Trade-offs**: Introduces mapping between DTOs, domain models, and JPA entities, plus port interfaces. To avoid unnecessary boilerplate, internal subpackages are created only where relevant to a module.
