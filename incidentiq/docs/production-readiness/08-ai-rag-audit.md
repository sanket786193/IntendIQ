# 08 — AI & RAG Audit

- **Audit Date**: 2026-12-10
- **Reference Details**: [08-ai-rag-evaluation.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/final-audit/08-ai-rag-evaluation.md)

---

## Verified Track A (Deterministic Provider, Security & Math)

- **AI Root Cause Analysis**: `InvestigationSchedulingService` + `InvestigationExecutionService` persist `investigation_jobs`, scrub logs (`ContextSanitizer`), fence untrusted data (`ClasspathPromptTemplateAdapter`), enforce token budgets (`TokenBudgetManager`), restrict `IncidentInvestigationTools` to 6 server-bound read-only tools capped at `maxCalls`, and validate JSON structure + evidence IDs via 9-stage `AiResponseValidator`. Hypotheses stay separate from human `incident_resolutions`. Zero automatic remediation exists. `20` evaluation scenarios pass in `AnalysisUseCasesAndEvaluationTest`.
- **RAG & `pgvector` Pipeline**: `SafeDocumentParserAdapter` hardens TXT/MD/PDF/DOCX ingestion (XXE disabled, ZIP entry/byte caps, macro/path rejection); `HeadingAwareChunker` builds heading-aware overlapping chunks; `knowledge_embedding_cache` avoids duplicate calls; `JdbcKnowledgeRepositoryAdapter` restricts vector & FTS queries strictly by `c.project_id = :projectId AND d.deleted_at IS NULL AND d.active_version_id = c.document_version_id`; `ReciprocalRankFusion` merges rankings cleanly (`20` scenarios pass in `RagUseCasesAndEvaluationTest`).
- **Phase 13 Keyword Escaping Fix (`DEF-P13-001`)**: `JdbcKnowledgeRepositoryAdapter.keywordSearch()` escapes `\`, `%`, `_` with `ESCAPE '\'` (`RagKeywordEscapingTest`).

## Track B (Real Providers & Live `pgvector` — Unverified / Blocked)
- `OpenAiProviderAdapter`, `OllamaProviderAdapter`, `OpenAiEmbeddingAdapter`, and `OllamaEmbeddingAdapter` compile cleanly and are selected via `INCIDENTIQ_AI_PROVIDER` / `INCIDENTIQ_EMBEDDING_PROVIDER`, remaining **`IMPLEMENTED_UNVERIFIED`** here (no external keys or running Ollama server).
- Live PostgreSQL `pgvector` cosine distance & GIN FTS queries (`RagPgvectorKafkaIntegrationTest`) remain **`BLOCKED`** without Docker.
