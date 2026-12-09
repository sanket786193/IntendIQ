# Phase 08 — AI Analysis Test Plan & Observed Verification Status

## Test Coverage Matrix

| Suite | Scope | Docker Required | Observed Result (`2026-12-06`) |
| --- | --- | --- | --- |
| `AnalysisDomainAndValidationTest` | `InvestigationJob` state machine/leases, `ContextSanitizer`, `ContextEvidenceSelector`, `TokenBudgetManager`, 9-stage `AiResponseValidator`, `ProviderResilienceGuard`, `CostEstimator` | No | **7/7 Passed** |
| `AnalysisUseCasesAndEvaluationTest` | Scheduling policies/budgets/idempotency/cancel/retry, 1-pass validation repair, feedback validation, scoped tool queries, 20-scenario `EvaluationMetricsCalculator` benchmark (`TEST` provider) | No | **4/4 Passed** |
| `AnalysisWebSecuritySliceTest` | JWT auth, API key rejection, `VIEWER`/`RESPONDER`/`OWNER` RBAC, bean validation (`400`) on `AnalysisController` & `ProjectAiController` | No | **1/1 Passed** |
| `ArchitectureFitnessTest` | Phase 08 domain isolation, port purity, consumer/infrastructure boundaries, zero module cycles | No | **23/23 Passed** |
| Full non-Docker test run (`-Dtest=!*IntegrationTest,!*ApplicationTests`) | Phases 01–08 unit, web slice, and ArchUnit suites | No | **126/126 Passed** (`0` failures, `0` skipped) |
| `AiAnalysisPostgresKafkaIntegrationTest` | End-to-end PostgreSQL (`V8`) + Kafka KRaft + `DeterministicTestLlmProviderAdapter` (auto/manual, retry, lease recovery, feedback, isolation, prompt injection) | Yes (PostgreSQL + Kafka) | **Compiled (`test-compile` passed); Runtime `BLOCKED`** (Docker Desktop daemon offline in workspace) |
| Live OpenAI / Ollama Integration Evaluation | Real API inference via `OpenAiProviderAdapter` / `OllamaProviderAdapter` | Yes / External API | **Not run (`IMPLEMENTED_UNVERIFIED`)** — no live API key or running Ollama daemon in offline workspace |
