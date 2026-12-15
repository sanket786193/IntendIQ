# RAG, Knowledge Base & pgvector Integration Verification

- **Modules Verified**: `rag`, `V9__init_rag_knowledge_base_schema.sql`, `frontend/src/pages/{KnowledgeBasePage,KnowledgeDocumentDetailPage}.tsx`
- **Status**: `VERIFIED_UNIT_AND_SLICE` / `BLOCKED_LIVE_PGVECTOR_AND_EMBEDDINGS` (`RagDomainChunkingAndRankingTest`, `RagUseCasesAndEvaluationTest`, `RagWebSecuritySliceTest` pass; `RagPgvectorKafkaIntegrationTest` blocked offline).

---

## 1. Ingestion, Upload Bounds, Chunking & Hybrid Retrieval

1. **Multipart Upload Alignment Fix (`DEF-INT-004`)**:
   - Backend `RagProperties` (`incidentiq.rag.documents.max-upload-bytes: 10485760`) and Nginx (`client_max_body_size 15m`) previously mismatched Spring Boot's default `1MB` multipart limit.
   - Configured `spring.servlet.multipart.max-file-size=10MB` & `max-request-size=12MB` in `application.yml` and added `@ExceptionHandler(MaxUploadSizeExceededException.class)` in `GlobalExceptionHandler` returning RFC 9457 `413 Payload Too Large` (`RagWebSecuritySliceTest` verified).
2. **Hybrid RRF Search & Strict Multi-Tenant SQL Isolation (`JdbcKnowledgeRepositoryAdapter.java`)**:
   - Semantic search (`e.embedding <=> CAST(:queryVec AS vector)`) and PostgreSQL FTS keyword search (`ts_rank_cd(c.search_vector, websearch_to_tsquery('english', :queryText))` + escaped `ILIKE`) both filter explicitly on:
     - `e.project_id = :projectId` / `c.project_id = :projectId` / `d.project_id = :projectId`
     - `d.deleted_at IS NULL`
     - `d.active_version_id = c.document_version_id`
     - Matching `embedding_model_key` and `embedding_dimension` (`768` default).
   - `RagHistoricalContextAdapter` is annotated `@Primary` + `@ConditionalOnProperty(prefix="incidentiq.rag", name="enabled", havingValue="true")`, cleanly replacing `NoOpHistoricalContextAdapter` when RAG is enabled while maintaining acyclic module dependencies. Note: `RagHistoricalContextAdapter.findSimilarHistoricalIncidents(...)` intentionally delegates retrieval through `retrieveKnowledgeForInvestigation(...)` (which retrieves both `RUNBOOK` and `HISTORICAL_INCIDENT` indexed chunks).
3. **Frontend Knowledge UX**:
   - Supports Markdown/PDF/TXT upload & paste ingestion, version history (`/versions`), chunk preview (`/chunks`), verification workflow (`/verify`), reindexing (`/reindex`), hybrid search, citation excerpts, and metadata editing (`PATCH /documents/{id}`).

---

## 2. Live Verification Gap (`BLOCKED`)

- Live `pgvector` HNSW/IVFFlat vector operator `<=>` execution, PostgreSQL `tsvector` ranking, and live Ollama `nomic-embed-text` / OpenAI `text-embedding-3-small` API calls require Docker `pgvector/pgvector:pg16` + live embedding provider.
