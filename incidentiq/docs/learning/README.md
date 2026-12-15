# IncidentIQ · field guide for a backend interview

Study the working tree based on **f7035fc**, branch Incident-Lifecycle-Management, December 14, 2026. Local edits and untracked files are included. Source links follow the working tree. All traces below are static unless explicitly attributed. No live deployment, throughput or AI quality is certified here. Code extracts select lines in file order and omit surrounding code. Open the linked file for executable context.

Start with the [publisher discrepancy](findings.md). It changes how to describe every event after incident creation. Then trace one request with chapter 4 and one crash with chapter 10. Use the [delivery summary](delivery-report.md) to check scope.

- [01 codebase overview](01-codebase-overview.md)
- [02 code reading roadmap](02-code-reading-roadmap.md)
- [03 java mastery](03-java-mastery.md)
- [04 spring boot mastery](04-spring-boot-mastery.md)
- [05 architecture mastery](05-architecture-mastery.md)
- [06 design patterns](06-design-patterns.md)
- [07 security mastery](07-security-mastery.md)
- [08 postgresql mastery](08-postgresql-mastery.md)
- [09 kafka mastery](09-kafka-mastery.md)
- [10 transactional outbox](10-transactional-outbox.md)
- [11 algorithms and dsa](11-algorithms-and-dsa.md)
- [12 incident detection](12-incident-detection.md)
- [13 incident lifecycle](13-incident-lifecycle.md)
- [14 spring ai mastery](14-spring-ai-mastery.md)
- [15 rag and pgvector](15-rag-and-pgvector.md)
- [16 redis mastery](16-redis-mastery.md)
- [17 concurrency mastery](17-concurrency-mastery.md)
- [18 reliability mastery](18-reliability-mastery.md)
- [19 observability mastery](19-observability-mastery.md)
- [20 docker and devops](20-docker-and-devops.md)
- [21 testing mastery](21-testing-mastery.md)
- [22 system design interview](22-system-design-interview.md)
- [23 interview question bank](23-interview-question-bank.md)
- [24 practical coding exercises](24-practical-coding-exercises.md)
- [25 project explanation scripts](25-project-explanation-scripts.md)
- [26 resume description](26-resume-description.md)
- [27 30 day study plan](27-30-day-study-plan.md)
- [28 mock interviews](28-mock-interviews.md)
- [29 project mastery checklist](29-project-mastery-checklist.md)

## Package walkthroughs

[auth](modules/auth.md) · [user](modules/user.md) · [security](modules/security.md) · [project](modules/project.md) · [service](modules/service.md) · [audit](modules/audit.md) · [ingestion](modules/ingestion.md) · [messaging](modules/messaging.md) · [detection](modules/detection.md) · [incident](modules/incident.md) · [analysis](modules/analysis.md) · [rag](modules/rag.md) · [notification](modules/notification.md) · [dashboard](modules/dashboard.md) · [reliability](modules/reliability.md) · [monitoring](modules/monitoring.md) · [common](modules/common.md) · [config](modules/config.md)

## Practice

258 questions with paired scenarios. Answer out loud before opening the explanations. The [solution manual](solutions.md) is separate. Use [mock prompts](28-mock-interviews.md) without looking at [examiner notes](examiner.md). The [schema](08-postgresql-mastery.md) and [test index](21-testing-mastery.md) are lookup material.
