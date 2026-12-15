# IncidentIQ Architecture Compliance Report

- **Verification Date**: 2026-12-08
- **Verification Engine**: ArchUnit (`com.tngtech.archunit:archunit-junit5:1.4.2`) via `ArchitectureFitnessTest` (`35/35` rules passing) + Manual Code Inspection

---

## 1. Architectural Pattern Verification

| Principle / Rule | Status | Evidence | Notes |
|---|---|---|---|
| **Domain Independence from Infrastructure** | `COMPLIANT` | `domainMustNotDependOnInfrastructure`, `incidentDomainMustRemainFrameworkFree`, `ingestionDomainMustRemainFrameworkFree`, `analysisDomainMustRemainFrameworkFree`, `ragDomainMustRemainFrameworkFree`, `notificationDomainMustRemainFrameworkFree`, `reliabilityDomainMustRemainFrameworkFree` | Verified across `1,045` compiled main classes; zero Spring, JPA, Jakarta Servlet, Kafka, Jackson, or Redis imports in `..domain..`. |
| **Application Ports & Adapters Isolation** | `COMPLIANT` | `applicationMustNotDependOnInfrastructure`, `domainAndPortsMustNotDependOnKafka`, `analysisPortsMustNotDependOnSpringAiOrKafka`, `ragPortsMustNotDependOnSpringAiOrKafkaOrJdbc`, `notificationPortsMustNotDependOnKafkaOrServlet`, `reliabilityPortsMustNotDependOnRedisOrServlet` | All external providers (PostgreSQL JDBC/JPA, Kafka, Redis, OpenAI, Ollama, SMTP, Slack, Webhook) sit behind outbound ports. |
| **Package-by-Feature Modular Monolith** | `COMPLIANT` | `com.incidentiq.{auth,user,project,service,ingestion,messaging,detection,incident,analysis,rag,notification,dashboard,reliability,monitoring,audit,security,common}` | Each business module owns its schema slice (`V1`–`V11`), domain, ports, use cases, and infrastructure adapters. |
| **No Unauthorized Cross-Module Persistence Access** | `COMPLIANT` | All module-boundary rules in `ArchitectureFitnessTest` (`35` rules) | Cross-module communication strictly uses public `application.port.in` contracts or Spring/Kafka domain events. |
| **Acyclic Module Graph** | `COMPLIANT` | `modulesMustBeFreeOfCycles` | `analysis` defines `HistoricalContextPort` implemented by `rag`'s `@Primary` `RagHistoricalContextAdapter`; `incident` consumes `DetectionEpisodeRecovered` events rather than `detection` importing `incident`. |
| **Controller & Consumer Delegation** | `COMPLIANT` | `controllersMustNotDependOnPersistence`, `kafkaConsumersMustDelegateToApplicationNotPersistence`, `detectionConsumersMustDelegateToApplicationNotPersistence`, `incidentConsumersMustDelegateToApplicationNotPersistence`, `analysisConsumersMustDelegateToApplicationServices`, `ragConsumersMustDelegateToApplicationServices` | Every REST controller delegates to inbound use-case ports; every Kafka consumer delegates to application services (never directly to repositories or LLM/embedding adapters). |
| **Constructor-Based Dependency Injection** | `MOSTLY_COMPLIANT` | Primary constructors across all services, controllers, and adapters | Optional cross-cutting `reliability` collaborators (`DistributedCachePort`, `CircuitBreakerPort`, `GracefulShutdownLifecycle`) use `@Autowired(required = false)` setters so modules degrade cleanly when Redis/reliability beans are disabled in slice tests. |
| **Transaction Boundaries** | `COMPLIANT` (after Phase 12 fix) | `OutboxPublishCoordinator`, `InvestigationExecutionService`, `IndexingExecutionService`, `NotificationDeliveryExecutionService` | **Phase 12 Defect Fixed**: `InvestigationExecutionService.recoverExpiredLeases()` and `IndexingExecutionService.recoverExpiredLeases()` previously executed `repository.recoverExpiredLeases(...)` outside `TransactionTemplate`; both were fixed to execute inside `transactionTemplate.execute(...)`. External LLM, embedding, and HTTP/SMTP I/O never execute inside open DB transactions. |

---

## 2. ArchUnit Execution Evidence

Executed via `.\mvnw.cmd test -o -B -Dtest=ArchitectureFitnessTest`:
- `35/35` ArchUnit fitness rules passed against `com.incidentiq` main classes.
- No rules were suppressed, relaxed, or excluded.
