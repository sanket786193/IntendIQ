# IncidentIQ Design Patterns

This document tracks both **implemented Phase 02 patterns** and **planned Phase 03+ patterns**.

---

## 1. Implemented Patterns (Phase 02 — Authentication & Authorization)

| Pattern | Where Implemented | Concrete Purpose |
|---|---|---|
| **Aggregate & Value Object** | `User`, `UserId`, `Email`, `RefreshToken` | Enforce email normalization, immutable identity, account status invariants, and default role assignment inside pure domain types. |
| **Repository & Persistence Adapter** | `UserRepositoryPort` -> `UserPersistenceAdapter`; `RefreshTokenRepositoryPort` -> `RefreshTokenPersistenceAdapter` | Isolate Spring Data JPA, `@EntityGraph`, `EntityManager`, and `PESSIMISTIC_WRITE` locking behind application outbound ports. |
| **Port & Adapter (Hexagonal)** | `TokenProviderPort` -> `NimbusJwtTokenProviderAdapter`; `PasswordEncoderPort` -> `SpringPasswordEncoderAdapter`; `AuthRateLimiterPort` -> `InMemoryAuthRateLimiterAdapter` | Keep JWT signing/hashing, Argon2id encoding, and rate limiting swappable without touching business use cases. |
| **Cross-Module Facade** | `UserAccountManagementPort`, `RecordAuthAuditUseCase` | Allow `auth` and `security` to interact with `user` and `audit` via explicit public interfaces without direct repository access or cycles. |
| **Chain of Responsibility** | `CorrelationIdFilter` + Spring Security `SecurityFilterChain` | Enforce correlation IDs, security headers, stateless JWT validation, and RBAC before requests reach controllers. |
| **Independent Audit Transaction** | `AuthAuditLogPersistenceAdapter` (`REQUIRES_NEW`) | Persist security audit records even when outer authentication requests fail. |

---

## 2. Planned Patterns (Phase 03+)

| Pattern | Target Modules | Rationale |
|---|---|---|
| **Transactional Outbox** | `messaging`, `incident`, `ingestion`, `detection` | Atomically persist domain changes and Kafka integration events. |
| **Strategy / Rule Evaluator** | `ingestion`, `detection`, `notification` | Support multiple alert parsers, correlation rules, and notification channels (`Slack`, `Email`, `Webhook`, `WebSocket`). |
| **Explicit State Machine** | `incident` | Enforce valid incident lifecycle transitions (`OPEN -> ACKNOWLEDGED -> INVESTIGATING -> MITIGATED -> RESOLVED -> CLOSED`). |
| **Adapter Isolation for AI & RAG** | `analysis`, `rag` | Isolate Spring AI `ChatClient`, prompt templates, and pgvector similarity search behind outbound ports. |
