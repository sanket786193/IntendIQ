# 03 — Architecture & Code Quality Audit

- **Audit Date**: 2026-12-10
- **Automated Gate**: `ArchitectureFitnessTest` (`35 / 35` ArchUnit rules passing).

---

## Verified Architectural Patterns

1. **Modular Monolith & Cycle Freedom**: All 13 feature modules (`auth`, `user`, `project`, `service`, `audit`, `ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, `dashboard`) + `security`, `reliability`, `monitoring`, `common`, `config` form a strictly acyclic module graph enforced by ArchUnit.
2. **Hexagonal Layer Isolation**: `domain` packages contain zero Spring/SQL/Kafka/Redis/Servlet imports; REST controllers and Kafka consumers depend exclusively on `application.port.in` use cases; adapters implement `application.port.out`.
3. **Persistence Hybrid**: Identity/tenant modules (`user`, `auth`, `project`, `service`, `audit`) use Spring Data JPA entities cleanly mapped to domain models; high-throughput modules (`ingestion`, `messaging`, `detection`, `incident`, `analysis`, `rag`, `notification`, `dashboard`) use parameterized `NamedParameterJdbcTemplate` SQL adapters.
4. **Thread-Safe Constructor DI**: Services, filters, and controllers inject dependencies cleanly via constructors; mutable shared state uses bounded `ConcurrentHashMap` structures (`MAX_LOCK_STRIPES = 4096` in `RedisCacheAsideAdapter`, `MAX_LOCAL_BUCKETS` in `RedisTokenBucketRateLimiter`, expiry eviction in `InMemoryAuthRateLimiter`, project clean-up in `SseNotificationBrokerAdapter`).
5. **Resource Lifecycle Improvement**: Fixed `ProviderResilienceGuard` and `EmbeddingResilienceGuard` in this audit by implementing `DisposableBean.destroy()` (`shutdownNow()`) so daemon fixed thread pools shut down cleanly on context close (`ResilienceExecutorShutdownTest`).

## Code Quality Deductions
- **Unused Maven Starters**: `pom.xml` declares `spring-boot-starter-websocket`, `spring-boot-starter-security-oauth2-client`, and `spring-ai-starter-mcp-client` (`enabled: false`), which add unused classpath weight (`P2`).
- **Pre-Existing Deprecations**: 4 javac deprecation warnings remain in `OpenAiProviderAdapter`, `OllamaProviderAdapter` (`toolCallbacks`), and `MessagingKafkaConfig` (`buildProducerProperties()`/`buildConsumerProperties()`).
