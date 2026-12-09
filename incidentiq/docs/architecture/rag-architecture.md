# Phase 09 — RAG, Knowledge Base & pgvector Architecture

## 1. Purpose
The `com.incidentiq.rag` module provides project-isolated knowledge ingestion, chunking, embedding generation, hybrid PostgreSQL (`pgvector` + `TSVECTOR` full-text search) retrieval, and historical incident indexing to enrich Phase 08 AI root-cause investigations with grounded `K*` and `H*` citations.

## 2. Hexagonal Module Structure
- **`rag.domain`**: Pure domain models (`KnowledgeDocument`, `KnowledgeDocumentVersion`, `DocumentChunk`, `IndexingJob`, `EmbeddingModelDescriptor`, `RetrievalQuery`, `SearchResult`, `KnowledgeCitation`, `ProjectRagSettings`), domain policies (`IndexingTransitionPolicy`, `ChecksumCalculator`, `DocumentSanitizer`), and domain events (`RagLifecycleDomainEvent`). Zero Spring/Spring AI/Kafka dependencies.
- **`rag.application`**: Input ports (`ManageKnowledgeUseCase`, `ExecuteIndexingUseCase`, `SearchKnowledgeUseCase`, `IndexHistoricalIncidentUseCase`), output ports (`KnowledgeRepositoryPort`, `VectorSearchPort`, `KeywordSearchPort`, `EmbeddingProviderPort`, `DocumentParserPort`, `IncidentKnowledgeSourcePort`, `RagEventPublisherPort`, `RagConfigPort`, `RagMetricsPort`), chunking (`HeadingAwareChunker`), fusion/reranking (`ReciprocalRankFusion`, `ContextReranker`), evaluation (`RagEvaluationCalculator`), and use case services.
- **`rag.infrastructure`**: Safe document parsing (`SafeDocumentParserAdapter` supporting TXT, Markdown, text PDF, and OOXML DOCX with Zip-bomb/XXE protections), Spring AI embedding adapters (`OpenAiEmbeddingAdapter`, `OllamaEmbeddingAdapter`, `@Profile("test")` `DeterministicEmbeddingTestAdapter`), `JdbcKnowledgeRepositoryAdapter` (`pgvector` cosine distance + PostgreSQL GIN `TSVECTOR`), Kafka consumers (`KafkaKnowledgeIndexingConsumer`, `KafkaHistoricalIncidentConsumer`), `BoundedIndexingWorkerScheduler`, `RagHistoricalContextAdapter` (`@Primary` implementation of `analysis`'s `HistoricalContextPort`), and `KnowledgeController`.

## 3. Retrieval & Citation Pipeline
```mermaid
flowchart LR
    Q["Incident Context / User Query"] --> Embed["EmbeddingProviderPort"]
    Q --> FTS["PostgreSQL TSVECTOR GIN Search"]
    Embed --> Vec["pgvector Cosine Similarity (<=>)"]
    Vec --> RRF["Reciprocal Rank Fusion (k=60)"]
    FTS --> RRF
    RRF --> Rerank["ContextReranker (Trust Boost + Per-Doc Cap)"]
    Rerank --> Budget["Token Budget Guard"]
    Budget --> Audit["retrieval_records & retrieval_citations"]
    Audit --> Phase08["Phase 08 IncidentContextBuilder (K* / H* Citations)"]
```

## 4. Resilience & Version Safety
- Embedding providers run behind `EmbeddingResilienceGuard` (`Semaphore` bulkhead, wall-clock timeout, circuit breaker, L2 finite-vector verification).
- During `HYBRID` retrieval, if the embedding provider fails or times out, `KnowledgeRetrievalService` degrades gracefully to PostgreSQL `KEYWORD` (`TSVECTOR`) search (`degradedMode=true`).
- Reindexing builds a new `knowledge_document_versions` revision and preserves the previous `active_version_id` until chunk completeness and atomic activation succeed.
- Chunk SHA-256 checksums (`knowledge_embedding_cache`) prevent redundant embedding API calls when unchanged chunks are reindexed.
