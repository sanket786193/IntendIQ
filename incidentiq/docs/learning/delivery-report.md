# Phase 15 · learning handoff

The working tree at f7035fc plus local changes contains a Java 21, Spring Boot 4.2.0 and Spring AI 2.1.0 application with Spring Security, JPA, JDBC, Flyway, PostgreSQL and pgvector, Kafka and Redis. React 18, TypeScript and Vite provide the client. Docker, Nginx, GitHub Actions, Micrometer, Prometheus, Grafana and tracing configuration support delivery and operations. See [pom.xml](../../pom.xml) and [package.json](../../frontend/package.json).

## Inventory

874 main Java files excluding package-info, 64 test Java files, 11 migrations and 52 table definitions indexed. Package maps combine automated source extraction with targeted walkthroughs. They are not a line-by-line correctness audit.

[auth](modules/auth.md) · [user](modules/user.md) · [security](modules/security.md) · [project](modules/project.md) · [service](modules/service.md) · [audit](modules/audit.md) · [ingestion](modules/ingestion.md) · [messaging](modules/messaging.md) · [detection](modules/detection.md) · [incident](modules/incident.md) · [analysis](modules/analysis.md) · [rag](modules/rag.md) · [notification](modules/notification.md) · [dashboard](modules/dashboard.md) · [reliability](modules/reliability.md) · [monitoring](modules/monitoring.md) · [common](modules/common.md) · [config](modules/config.md)

## Decisions to defend

Read [01 codebase overview](01-codebase-overview.md) and [02 code reading roadmap](02-code-reading-roadmap.md). Follow SecurityConfig → LogIngestionService → OutboxEnqueueService → OutboxPublishCoordinator → KafkaDetectionLogConsumer → DetectionEngineService → AutomaticIncidentCreationService. Keep domain behavior separate from transport adapters. Strategy, registry, adapters, repository ports and receipt-based consumers appear in [06 design patterns](06-design-patterns.md). Durable PostgreSQL state, leases and version predicates trade coordination cost for recoverability. Independent Kafka consumers trade immediate consistency for decoupled processing. Window bounds, fingerprints, token buckets, rank fusion and pruning are in [11 algorithms and dsa](11-algorithms-and-dsa.md). Compare evidence validity and factual accuracy in [14 spring ai mastery](14-spring-ai-mastery.md) and [15 rag and pgvector](15-rag-and-pgvector.md). For degradation and diagnostic limits see [18 reliability mastery](18-reliability-mastery.md) and [19 observability mastery](19-observability-mastery.md).

## Practice counts

- Java — 26
- Spring — 26
- Security — 20
- Patterns — 26
- PostgreSQL — 26
- Kafka — 30
- Redis — 16
- Algorithms — 16
- AI and retrieval — 26
- Operations — 20
- Delivery — 16
- Testing — 10

258 total prompts with scenario pairs, 30 exercises and a separate solution manual. Follow [27 30 day study plan](27-30-day-study-plan.md) for 30 two-hour days, use [26 resume description](26-resume-description.md) for portfolio wording and run the five rounds in [28 mock interviews](28-mock-interviews.md) after practicing [25 project explanation scripts](25-project-explanation-scripts.md).

## Verification boundary

The [historical final report](../FINAL-PROJECT-REPORT.md) and [readiness assessment](../production-readiness/15-production-readiness-report.md) are snapshots. Counts and claims can differ from this working tree. No live Docker, database, broker, provider, browser, benchmark, backup, public rollout, security scan or test suite execution was performed here. [F1](findings.md) affects downstream event claims. Single-host failure, process-local SSE and ambiguous external delivery remain design limitations. Capacity examples are hypothetical. Only learning documents were prepared.
