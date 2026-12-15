# 15 rag and pgvector

[Contents](README.md) · [16 redis mastery](16-redis-mastery.md) →

Retrieval-augmented generation fetches relevant passages at question time. It changes prompt context while model weights stay fixed. For example, a prior connection pool incident can suggest a diagnostic query. The current outage might instead be network loss.

### Intended data path

```mermaid
sequenceDiagram
    User->>KnowledgeManagementService: Upload under project
    KnowledgeManagementService->>DB: Document revision and indexing intent
    IndexingExecutionService->>DB: Claim job
    IndexingExecutionService->>Embedding: Bounded chunk texts
    Embedding-->>DB: Vectors via persistence adapter
    Investigation->>KnowledgeRetrievalService: Scoped query
    KnowledgeRetrievalService->>Embedding: Query vector
    KnowledgeRetrievalService->>DB: Semantic and keyword candidates
    KnowledgeRetrievalService-->>Investigation: Ranked context and citations
    Investigation->>LLM: Evidence and instructions
    LLM-->>Investigation: JSON for validation
```

[SafeDocumentParserAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/document/parser/SafeDocumentParserAdapter.java) extracts and sanitizes bounded text. HeadingAwareChunker preserves heading or page context and caps overlap. Store document identity separately from a particular revision and chunk. Embeddings are learned coordinate arrays. Compare vectors from a compatible model and dimension. Base default 768 is configurable and V9 uses VECTOR without a fixed column dimension. Validate mismatches. The SQL uses cosine distance. A dot product alone depends on magnitude unless normalized. Euclidean distance measures straight-line separation.



[JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```java
content_checksum = ?, active_version_id = ?, status = ?, verification_status = ?,
StringBuilder where = new StringBuilder("WHERE project_id = :projectId AND deleted_at IS NULL ");
StringBuilder where = new StringBuilder("WHERE project_id = :projectId AND deleted_at IS NULL ");
sanitized_content, source_metadata, embedding_model_key, embedding_dimension,
source_metadata, embedding_model_key, embedding_dimension, preprocessing_version,
source_metadata, embedding_model_key, embedding_dimension, preprocessing_version,
chunk_id, project_id, embedding_model_key, embedding_dimension, embedding, created_at
ON CONFLICT (chunk_id, embedding_model_key) DO NOTHING
AND embedding_model_key = ? AND preprocessing_version = ?
id, project_id, content_checksum, embedding_model_key,
ON CONFLICT (project_id, content_checksum, embedding_model_key, preprocessing_version)
"SELECT " + JOB_COLUMNS + " FROM knowledge_indexing_jobs WHERE project_id = :projectId "
"SELECT COUNT(*) FROM knowledge_indexing_jobs WHERE project_id = :projectId " + extra,
WHERE c.project_id = ? AND d.deleted_at IS NULL AND d.active_version_id = c.document_version_id) AS active_chunks,
(1.0 - (e.embedding <=> CAST(:queryVec AS vector))) AS score
WHERE e.project_id = :projectId
AND c.project_id = :projectId
AND d.project_id = :projectId
AND d.active_version_id = c.document_version_id
AND e.embedding_model_key = :modelKey
```



[KnowledgeRetrievalService](../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java)

```java
private final KeywordSearchPort keywordSearchPort;
private final ReciprocalRankFusion rrf;
private final ContextReranker reranker;
KeywordSearchPort keywordSearchPort,
ReciprocalRankFusion rrf,
ContextReranker reranker,
this.keywordSearchPort = keywordSearchPort;
this.reranker = reranker;
response.semanticHits(),
response.keywordHits(),
List<SearchResult> semanticResults = List.of();
List<SearchResult> keywordResults = List.of();
if (strategy == RetrievalStrategy.SEMANTIC || strategy == RetrievalStrategy.HYBRID) {
semanticResults = vectorSearchPort.semanticSearch(
config.semanticCandidateCount()
metrics.recordSemanticDuration(Duration.ofNanos(System.nanoTime() - semStart));
if (strategy == RetrievalStrategy.SEMANTIC) {
log.warn("Semantic retrieval failed in HYBRID mode for projectId={}; degrading to KEYWORD: {}",
if (strategy == RetrievalStrategy.KEYWORD || strategy == RetrievalStrategy.HYBRID) {
```

Use RagHistoricalContextAdapter to trace the bridge into IncidentContextBuilder. Historical events depend on lifecycle publication. Search evaluation in RagEvaluationCalculator uses relevant document IDs. Precision@K measures relevant fraction, recall@K coverage, reciprocal rank rewards early hits, hit rate asks whether anything relevant appeared, and nDCG discounts lower ranks. Evaluate attribution and unsupported claims separately.

### What happens before embedding?

[SafeDocumentParserAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/document/parser/SafeDocumentParserAdapter.java) · The parser inspects bounded bytes and extracts sanitized content. It checks signatures and archive entries beyond the filename.

**Try it** — Does clean text imply trusted instructions? Write a counterexample before reading the answer key.

### What makes a document searchable?

[IndexingExecutionService](../../src/main/java/com/incidentiq/rag/application/usecase/IndexingExecutionService.java) · Indexing transforms a particular revision into searchable chunks and embeddings. Durable work separates this from upload acceptance.

**Try it** — What if the embedding provider fails halfway? Write a counterexample before reading the answer key.

### Why pgvector here?

[JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java) · SQL can combine scoped metadata and vector distance in one database. Cosine distance orders embeddings while relational predicates constrain candidates.

**Try it** — Does V9 implement HNSW? Write a counterexample before reading the answer key.

### How is search scoped?

[KnowledgeRetrievalService](../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java) · The public search requires VIEW_KNOWLEDGE and passes the project into retrieval. Top K is bounded for explicit requests and filters narrow results.

**Try it** — How do you prove isolation? Write a counterexample before reading the answer key.

### How would you assess retrieval quality?

[RagEvaluationCalculator](../../src/main/java/com/incidentiq/rag/application/evaluation/RagEvaluationCalculator.java) · Compare retrieved document IDs against labeled expected evidence. Measure retrieval separately from the generated answer using fixed queries.

**Try it** — Why include queries with no relevant document? Write a counterexample before reading the answer key.
