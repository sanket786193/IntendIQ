# IncidentIQ AI & RAG Security Verification Report

- **Verification Date**: 2026-12-08
- **Audited Modules**: `com.incidentiq.analysis` (Phase 08) & `com.incidentiq.rag` (Phase 09)

---

## 1. Threat Controls Matrix

| AI / RAG Risk | Control Implemented | Source Evidence | Verification Evidence | Status |
|---|---|---|---|---|
| **Prompt Injection via Logs / Stack Traces** | `ContextSanitizer.sanitizeAndBound(...)` strips control chars, neutralizes instruction-override markers (`ignore previous instructions`, `system:`, `<\|im_start\|>`), masks secrets/API keys/JWTs, and bounds context length. | `ContextSanitizer.java`, `IncidentContextBuilder.java` | `AnalysisDomainAndValidationTest` (`7/7`) | `VERIFIED_COMPLETE` |
| **Prompt Injection via Uploaded Documents / Runbooks** | `DocumentSanitizer` + `SafeDocumentParser` validate MIME/magic bytes, enforce `10 MiB` upload & `1M` char bounds, strip scripts/control chars, and treat RAG excerpts purely as quoted historical context (`rag-root-cause-system-v1.txt`). | `DocumentSanitizer.java`, `SafeDocumentParserAdapter.java` | `RagDomainChunkingAndRankingTest` (`7/7`) | `VERIFIED_COMPLETE` |
| **Cross-Project Vector / Keyword Retrieval** | Every SQL query (`knowledge_chunks`, `knowledge_embeddings`, `knowledge_documents`) enforces `WHERE project_id = :projectId` after `ProjectAccessPort.requireAccess(..., VIEW_KNOWLEDGE)`. | `JdbcKnowledgeRepositoryAdapter.java`, `KnowledgeRetrievalService.java` | `RagUseCasesAndEvaluationTest`, `RagWebSecuritySliceTest`; live pgvector IT pending Docker | `VERIFIED_COMPLETE` (unit/slice) / `IMPLEMENTED_UNVERIFIED` (pgvector SQL) |
| **Deleted / Stale Document Leakage** | Soft-deleted (`deleted_at IS NOT NULL` or `status = 'DELETED'`) and superseded chunk versions are excluded from search & citation resolution. | `KnowledgeManagementService.java`, `JdbcKnowledgeRepositoryAdapter.java` | `RagUseCasesAndEvaluationTest` | `VERIFIED_COMPLETE` |
| **Unsafe Tool Invocation** | `IncidentInvestigationTools.createScopedTools(projectId, incidentId, maxCalls)` binds `projectId` and `incidentId` server-side in closures (LLM cannot supply arbitrary IDs), exposes strictly 6 read-only tools, sanitizes query args, and caps total invocations via `AtomicInteger`. | `IncidentInvestigationTools.java` | `IncidentInvestigationToolsTest` (added Phase 12) | `VERIFIED_COMPLETE` |
| **Fabricated Evidence Citations & Hallucinations** | 9-stage `AiResponseValidator` parses strict JSON schema, rejects nonexistent `evidenceIds` or `historicalKnowledgeIds` not present in the context registry, enforces minimum verification steps, and allows `INSUFFICIENT_EVIDENCE` rather than inventing root causes. | `AiResponseValidator.java`, `StructuredOutputCodecPort` | `AnalysisDomainAndValidationTest`, `AnalysisUseCasesAndEvaluationTest` | `VERIFIED_COMPLETE` |
| **Secret Leakage to External LLM Providers** | `ContextSanitizer` redacts Bearer tokens, `iiq_*` service API keys, `sk-*` keys, passwords, and private key blocks before building `LlmProviderRequest`. | `ContextSanitizer.java`, `PromptTemplateService.java` | `AnalysisDomainAndValidationTest` | `VERIFIED_COMPLETE` |
| **Unbounded API Spending / DoS** | Per-project `monthlyTokenBudget` & `maxJobsPerDay` quotas enforced in `InvestigationSchedulingService`; `TokenBudgetManager` caps input/output tokens; `ApiRateLimitAndBackpressureFilter` enforces `AI_INVESTIGATION` (`10/hr`) and `KNOWLEDGE_UPLOAD` (`20/hr`) token buckets (fail-closed on Redis outage); `UnifiedCircuitBreakerAdapter` opens after repeated provider failures. | `InvestigationSchedulingService.java`, `TokenBudgetManager.java`, `ApiRateLimitAndBackpressureFilter.java`, `ProviderResilienceGuard.java` | `AnalysisUseCasesAndEvaluationTest`, `ReliabilityWebSecuritySliceTest`, `ResilienceCircuitBreakerBackpressureTest` | `VERIFIED_COMPLETE` |
| **Autonomous Remediation Risk** | IncidentIQ emits human-reviewable `RemediationRecommendation` objects with `requiresHumanApproval` and `riskLevel`; zero shell execution, Kubernetes API, or DB mutation tools exist. | `RemediationRecommendation.java`, `IncidentInvestigationTools.java` | Code inspection & `IncidentInvestigationToolsTest` | `VERIFIED_COMPLETE` |

---

## 2. Real-Provider vs Deterministic Test Verification

- **Deterministic Evaluation (`TEST` adapters)**: `AnalysisUseCasesAndEvaluationTest` (`20` scenarios) and `RagUseCasesAndEvaluationTest` (`20` scenarios) pass deterministically without external API keys.
- **Live OpenAI / Ollama Adapters**: `OpenAiProviderAdapter`, `OllamaProviderAdapter`, `OpenAiEmbeddingAdapter`, and `OllamaEmbeddingAdapter` compile cleanly and implement timeouts, circuit breakers, and schema validation, but live external calls remain `IMPLEMENTED_UNVERIFIED` until `OPENAI_API_KEY` or a running `ollama` instance is supplied (`INCIDENTIQ_AI_EVAL_LIVE=true`).
