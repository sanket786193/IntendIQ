# Phase 13 — Independent AI & RAG Evaluation Audit

- **Audit Date**: 2026-12-10
- **Evaluator Scope**: Distinguishes **Track A (Deterministic Test Provider & Safety Controls)** from **Track B (Live OpenAI / Ollama / `pgvector` Semantic Retrieval)** honestly per §12.

---

## Track A — Deterministic Provider, Pipeline & Security Controls (`VERIFIED`)

Verified via `AnalysisDomainAndValidationTest`, `AnalysisUseCasesAndEvaluationTest` (20 AI scenarios), `IncidentInvestigationToolsTest`, `RagDomainChunkingAndRankingTest`, `RagUseCasesAndEvaluationTest` (20 RAG scenarios), and Phase 13 `RagKeywordEscapingTest`:
1. **Durable Job Orchestration**: `InvestigationSchedulingService` deduplicates automatic triggers (`findJobByAutoTrigger`), enforces project token budgets (`TokenBudgetManager`), and transitions jobs cleanly across `QUEUED`, `RUNNING`, `RETRY_SCHEDULED`, `COMPLETED`, `FAILED`, and `CANCELLED`. Phase 12 transactional lease recovery fixes remain intact.
2. **Prompt Injection & Secret Scrubbing**: `ContextSanitizer` redacts sensitive credential/secret tokens and truncates untrusted log fields; `ClasspathPromptTemplateAdapter` separates system instructions from untrusted logs/knowledge; `SafeDocumentParserAdapter` rejects OOXML macros and blocks XXE/ZIP traversal.
3. **Bounded Scoped Tools**: `IncidentInvestigationTools.createScopedTools(projectId, incidentId, maxCalls)` binds tenant identifiers server-side in closures (LLM arguments cannot alter project/incident targets), exposes 6 read-only query tools, and aborts via `IllegalStateException` (surfaced as `ToolExecutionException`) if `maxCalls` is exceeded (`IncidentInvestigationToolsTest`).
4. **Structured Output & Citation Rejection**: 9-stage `AiResponseValidator` parses strict JSON schemas, supports explicit `INSUFFICIENT_EVIDENCE` (`AnalysisStatus`), and rejects hypotheses referencing non-existent or out-of-scope evidence IDs.
5. **Hybrid Chunking & RRF Math**: `HeadingAwareChunker` splits Markdown/plain sections with token overlap; `ReciprocalRankFusion` merges semantic rank lists and keyword rank lists cleanly (`1 / (k + rank)`), capped per document to maintain source diversity.
6. **Keyword Search Escaping (`DEF-P13-001` Remediated)**: Fixed unescaped `ILIKE :likeTerm` in `JdbcKnowledgeRepositoryAdapter.keywordSearch()` so literal `%`, `_`, and `\` characters cannot inflate match scores or trigger full-project scans.
7. **Tenant & Deleted-Doc Isolation**: Both vector and FTS queries enforce `c.project_id = :projectId AND d.deleted_at IS NULL AND d.active_version_id = c.document_version_id`.

---

## Track B — Real Provider & Live `pgvector` Evaluation (`IMPLEMENTED_UNVERIFIED` / `BLOCKED`)

- **Real OpenAI (`OpenAiProviderAdapter`, `OpenAiEmbeddingAdapter`)**: Code compiles (`spring-ai-starter-model-openai`) and honors `INCIDENTIQ_AI_PROVIDER=openai` / `INCIDENTIQ_EMBEDDING_PROVIDER=openai`, **not executed** because no external OpenAI API key is configured/authorized here.
- **Real Ollama (`OllamaProviderAdapter`, `OllamaEmbeddingAdapter`)**: Code compiles (`spring-ai-starter-model-ollama`) and targets `OLLAMA_BASE_URL`, **not executed** because no local Ollama daemon or GPU container is running.
- **Live PostgreSQL `pgvector` Cosine Similarity & GIN `tsvector`**: **BLOCKED** locally because Docker Desktop is offline (`RagPgvectorKafkaIntegrationTest` not executed).

> **Strict Assessment Rule**: Deterministic test embeddings and fixtures verify ranking formulas, schema parsers, and validator gates only—they **do not** prove live LLM reasoning accuracy, Precision@K/Recall@K on real semantic text, or hallucination resistance under novel OpenAI/Ollama prompts. Those require opt-in live execution against configured providers.
