# rag

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Documents become versioned chunks and embeddings. Scoped queries return ranked evidence for people or investigation context.

KnowledgeRetrievalService.search requires VIEW_KNOWLEDGE. JdbcKnowledgeRepositoryAdapter.semanticSearch orders by cosine distance. keywordSearch uses text search and escaped matching. Exact distance evaluation over n vectors of dimension d costs O(nd). Receipt and version tests are necessary when a job is reclaimed mid-index.

## Walk the boundary



[IndexingExecutionService](../../../src/main/java/com/incidentiq/rag/application/usecase/IndexingExecutionService.java)

```java
public IndexingExecutionService(
public int processPendingBatch(String workerId) {
List<IndexingJob> claimed = transactionTemplate.execute(status ->
repository.claimPendingBatch(workerId, token, now, leaseUntil, config.maxConcurrentIndexingJobs())
public boolean executeJobById(UUID jobId, String workerId) {
IndexingJob claimed = transactionTemplate.execute(status ->
repository.claimSpecificJob(jobId, workerId, token, now, leaseUntil).orElse(null)
public int recoverExpiredLeases() {
Integer recovered = transactionTemplate.execute(status ->
@Transactional(readOnly = true)
public PagedResponse<IndexingJob> listJobs(UUID projectId, UUID documentIdFilter, UUID actingUserId, int page, int size) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
@Transactional(readOnly = true)
public IndexingJob getJob(UUID projectId, UUID jobId, UUID actingUserId) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
@Transactional
public IndexingJob cancelJob(UUID projectId, UUID jobId, UUID actingUserId, String reason) {
ProjectAccessContext access = projectAccessPort.requireAccess(
throw new ProjectArchivedException("Archived projects cannot cancel indexing jobs");
throw new RagVersionConflictException("Indexing job modified concurrently");
@Transactional
```



[KnowledgeRetrievalService](../../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java)

```java
public KnowledgeRetrievalService(
@Transactional(readOnly = true)
public KnowledgeSearchResponse search(SearchKnowledgeCommand cmd) {
projectAccessPort.requireAccess(cmd.projectId(), cmd.actingUserId(), ProjectPermission.VIEW_KNOWLEDGE);
throw new InvalidRagInputException("Search query must not be blank");
auditUseCase.record(
@Transactional(readOnly = true)
public ProjectRagSettings getSettings(UUID projectId, UUID actingUserId) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
@Transactional
public ProjectRagSettings updateSettings(UpdateProjectRagSettingsCommand cmd) {
ProjectAccessContext access = projectAccessPort.requireAccess(
throw new ProjectArchivedException("Archived projects do not allow RAG settings changes");
throw new InvalidRagInputException("topK must be between 1 and 20");
auditUseCase.record(
@Transactional
public InvestigationRetrievalResult retrieveForInvestigation(UUID investigationJobId, RetrievalQuery query) {
return new InvestigationRetrievalResult(response, citations);
public ProjectRagSettings effectiveSettings(UUID projectId, Instant now) {
return new KnowledgeSearchResponse(
public record InvestigationRetrievalResult(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common, audit, project, service, incident, analysis, reliability, messaging. Key tables touched or relied on — knowledge_documents, knowledge_chunks, knowledge_embeddings, retrieval_records, retrieval_citations. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[KnowledgeController](../../../src/main/java/com/incidentiq/rag/infrastructure/web/controller/KnowledgeController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/knowledge")
@PostMapping("/documents")
@PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
@GetMapping("/documents")
@GetMapping("/documents/{documentId}")
@PatchMapping("/documents/{documentId}")
@DeleteMapping("/documents/{documentId}")
@GetMapping("/documents/{documentId}/versions")
@GetMapping("/documents/{documentId}/chunks")
@PostMapping("/documents/{documentId}/reindex")
@PostMapping("/documents/{documentId}/verify")
@GetMapping("/indexing-jobs")
@GetMapping("/indexing-jobs/{jobId}")
@PostMapping("/indexing-jobs/{jobId}/retry")
@PostMapping("/indexing-jobs/{jobId}/cancel")
@PostMapping("/search")
@GetMapping("/statistics")
@GetMapping("/settings")
@PutMapping("/settings")
```

## Design review

Documents become versioned chunks and embeddings. What breaks if you collapse the boundary between IndexingExecutionService and KnowledgeRetrievalService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A document changes while its old revision is embedding. Test publication against the current revision and recheck filters. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [RagDomainChunkingAndRankingTest](../../../src/test/java/com/incidentiq/rag/RagDomainChunkingAndRankingTest.java), [RagKeywordEscapingTest](../../../src/test/java/com/incidentiq/rag/RagKeywordEscapingTest.java), [RagPgvectorKafkaIntegrationTest](../../../src/test/java/com/incidentiq/rag/RagPgvectorKafkaIntegrationTest.java), [RagUseCasesAndEvaluationTest](../../../src/test/java/com/incidentiq/rag/RagUseCasesAndEvaluationTest.java), [RagWebSecuritySliceTest](../../../src/test/java/com/incidentiq/rag/RagWebSecuritySliceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [ChunkingStrategy](../../../src/main/java/com/incidentiq/rag/application/chunking/ChunkingStrategy.java) · application.chunking.ChunkingStrategy — interface ChunkingStrategy
- [HeadingAwareChunker](../../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java) · application.chunking.HeadingAwareChunker — chunk, estimateTokens
- [CreateKnowledgeDocumentCommand](../../../src/main/java/com/incidentiq/rag/application/command/CreateKnowledgeDocumentCommand.java) · application.command.CreateKnowledgeDocumentCommand — record CreateKnowledgeDocumentCommand
- [SearchKnowledgeCommand](../../../src/main/java/com/incidentiq/rag/application/command/SearchKnowledgeCommand.java) · application.command.SearchKnowledgeCommand — record SearchKnowledgeCommand
- [UpdateKnowledgeDocumentCommand](../../../src/main/java/com/incidentiq/rag/application/command/UpdateKnowledgeDocumentCommand.java) · application.command.UpdateKnowledgeDocumentCommand — record UpdateKnowledgeDocumentCommand
- [UpdateProjectRagSettingsCommand](../../../src/main/java/com/incidentiq/rag/application/command/UpdateProjectRagSettingsCommand.java) · application.command.UpdateProjectRagSettingsCommand — record UpdateProjectRagSettingsCommand
- [UploadKnowledgeDocumentCommand](../../../src/main/java/com/incidentiq/rag/application/command/UploadKnowledgeDocumentCommand.java) · application.command.UploadKnowledgeDocumentCommand — record UploadKnowledgeDocumentCommand
- [RagEvaluationCalculator](../../../src/main/java/com/incidentiq/rag/application/evaluation/RagEvaluationCalculator.java) · application.evaluation.RagEvaluationCalculator — evaluate, RetrievalEvaluationMetrics
- [ExecuteIndexingUseCase](../../../src/main/java/com/incidentiq/rag/application/port/in/ExecuteIndexingUseCase.java) · application.port.in.ExecuteIndexingUseCase — interface ExecuteIndexingUseCase
- [IndexHistoricalIncidentUseCase](../../../src/main/java/com/incidentiq/rag/application/port/in/IndexHistoricalIncidentUseCase.java) · application.port.in.IndexHistoricalIncidentUseCase — interface IndexHistoricalIncidentUseCase
- [ManageKnowledgeUseCase](../../../src/main/java/com/incidentiq/rag/application/port/in/ManageKnowledgeUseCase.java) · application.port.in.ManageKnowledgeUseCase — interface ManageKnowledgeUseCase
- [SearchKnowledgeUseCase](../../../src/main/java/com/incidentiq/rag/application/port/in/SearchKnowledgeUseCase.java) · application.port.in.SearchKnowledgeUseCase — interface SearchKnowledgeUseCase
- [DocumentParserPort](../../../src/main/java/com/incidentiq/rag/application/port/out/DocumentParserPort.java) · application.port.out.DocumentParserPort — interface DocumentParserPort
- [EmbeddingProviderPort](../../../src/main/java/com/incidentiq/rag/application/port/out/EmbeddingProviderPort.java) · application.port.out.EmbeddingProviderPort — interface EmbeddingProviderPort
- [IncidentKnowledgeSourcePort](../../../src/main/java/com/incidentiq/rag/application/port/out/IncidentKnowledgeSourcePort.java) · application.port.out.IncidentKnowledgeSourcePort — interface IncidentKnowledgeSourcePort
- [KeywordSearchPort](../../../src/main/java/com/incidentiq/rag/application/port/out/KeywordSearchPort.java) · application.port.out.KeywordSearchPort — interface KeywordSearchPort
- [KnowledgeRepositoryPort](../../../src/main/java/com/incidentiq/rag/application/port/out/KnowledgeRepositoryPort.java) · application.port.out.KnowledgeRepositoryPort — interface KnowledgeRepositoryPort
- [RagConfigPort](../../../src/main/java/com/incidentiq/rag/application/port/out/RagConfigPort.java) · application.port.out.RagConfigPort — interface RagConfigPort
- [RagEventPublisherPort](../../../src/main/java/com/incidentiq/rag/application/port/out/RagEventPublisherPort.java) · application.port.out.RagEventPublisherPort — interface RagEventPublisherPort
- [RagMetricsPort](../../../src/main/java/com/incidentiq/rag/application/port/out/RagMetricsPort.java) · application.port.out.RagMetricsPort — interface RagMetricsPort
- [VectorSearchPort](../../../src/main/java/com/incidentiq/rag/application/port/out/VectorSearchPort.java) · application.port.out.VectorSearchPort — interface VectorSearchPort
- [ContextReranker](../../../src/main/java/com/incidentiq/rag/application/ranking/ContextReranker.java) · application.ranking.ContextReranker — rerankAndDiversify
- [ReciprocalRankFusion](../../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java) · application.ranking.ReciprocalRankFusion — fuse
- [DocumentIngestionResult](../../../src/main/java/com/incidentiq/rag/application/result/DocumentIngestionResult.java) · application.result.DocumentIngestionResult — record DocumentIngestionResult
- [KnowledgeSearchResponse](../../../src/main/java/com/incidentiq/rag/application/result/KnowledgeSearchResponse.java) · application.result.KnowledgeSearchResponse — record KnowledgeSearchResponse
- [RetrievalQueryBuilder](../../../src/main/java/com/incidentiq/rag/application/retrieval/RetrievalQueryBuilder.java) · application.retrieval.RetrievalQueryBuilder — buildIncidentQuery
- [IndexingExecutionService](../../../src/main/java/com/incidentiq/rag/application/usecase/IndexingExecutionService.java) · application.usecase.IndexingExecutionService — processPendingBatch, executeJobById, recoverExpiredLeases, listJobs, getJob, cancelJob, retryJob
- [KnowledgeManagementService](../../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeManagementService.java) · application.usecase.KnowledgeManagementService — createTextDocument, uploadFileDocument, listDocuments, getDocument, updateDocument, reindexDocument, verifyDocument, deleteDocument, listVersions, listChunks
- [KnowledgeRetrievalService](../../../src/main/java/com/incidentiq/rag/application/usecase/KnowledgeRetrievalService.java) · application.usecase.KnowledgeRetrievalService — search, getSettings, updateSettings, retrieveForInvestigation, effectiveSettings, InvestigationRetrievalResult
- [RagLifecycleDomainEvent](../../../src/main/java/com/incidentiq/rag/domain/event/RagLifecycleDomainEvent.java) · domain.event.RagLifecycleDomainEvent — record RagLifecycleDomainEvent
- [DocumentParsingException](../../../src/main/java/com/incidentiq/rag/domain/exception/DocumentParsingException.java) · domain.exception.DocumentParsingException — class DocumentParsingException
- [EmbeddingProviderException](../../../src/main/java/com/incidentiq/rag/domain/exception/EmbeddingProviderException.java) · domain.exception.EmbeddingProviderException — isRetryable, getFailureCode, getRetryAfter
- [IndexingJobNotFoundException](../../../src/main/java/com/incidentiq/rag/domain/exception/IndexingJobNotFoundException.java) · domain.exception.IndexingJobNotFoundException — class IndexingJobNotFoundException
- [InvalidRagInputException](../../../src/main/java/com/incidentiq/rag/domain/exception/InvalidRagInputException.java) · domain.exception.InvalidRagInputException — class InvalidRagInputException
- [KnowledgeDocumentNotFoundException](../../../src/main/java/com/incidentiq/rag/domain/exception/KnowledgeDocumentNotFoundException.java) · domain.exception.KnowledgeDocumentNotFoundException — class KnowledgeDocumentNotFoundException
- [RagAccessDeniedException](../../../src/main/java/com/incidentiq/rag/domain/exception/RagAccessDeniedException.java) · domain.exception.RagAccessDeniedException — class RagAccessDeniedException
- [RagException](../../../src/main/java/com/incidentiq/rag/domain/exception/RagException.java) · domain.exception.RagException — class RagException
- [RagVersionConflictException](../../../src/main/java/com/incidentiq/rag/domain/exception/RagVersionConflictException.java) · domain.exception.RagVersionConflictException — class RagVersionConflictException
- [ChunkMetadata](../../../src/main/java/com/incidentiq/rag/domain/model/ChunkMetadata.java) · domain.model.ChunkMetadata — record ChunkMetadata
- [ChunkingMode](../../../src/main/java/com/incidentiq/rag/domain/model/ChunkingMode.java) · domain.model.ChunkingMode — enum ChunkingMode
- [DocumentCategory](../../../src/main/java/com/incidentiq/rag/domain/model/DocumentCategory.java) · domain.model.DocumentCategory — fromString
- [DocumentChunk](../../../src/main/java/com/incidentiq/rag/domain/model/DocumentChunk.java) · domain.model.DocumentChunk — record DocumentChunk
- [DocumentStatus](../../../src/main/java/com/incidentiq/rag/domain/model/DocumentStatus.java) · domain.model.DocumentStatus — enum DocumentStatus
- [DocumentType](../../../src/main/java/com/incidentiq/rag/domain/model/DocumentType.java) · domain.model.DocumentType — isHistoricalIncidentFamily, citationPrefix, fromString
- [DocumentVersionStatus](../../../src/main/java/com/incidentiq/rag/domain/model/DocumentVersionStatus.java) · domain.model.DocumentVersionStatus — enum DocumentVersionStatus
- [EmbeddingModelDescriptor](../../../src/main/java/com/incidentiq/rag/domain/model/EmbeddingModelDescriptor.java) · domain.model.EmbeddingModelDescriptor — modelKey
- [EmbeddingProviderType](../../../src/main/java/com/incidentiq/rag/domain/model/EmbeddingProviderType.java) · domain.model.EmbeddingProviderType — fromString
- [IndexingJob](../../../src/main/java/com/incidentiq/rag/domain/model/IndexingJob.java) · domain.model.IndexingJob — createQueued, claim, updateProgress, markCompleted, scheduleRetry, markFailed, cancel, recoverExpiredLease, getId, getProjectId
- [IndexingJobStatus](../../../src/main/java/com/incidentiq/rag/domain/model/IndexingJobStatus.java) · domain.model.IndexingJobStatus — isTerminal
- [KnowledgeCitation](../../../src/main/java/com/incidentiq/rag/domain/model/KnowledgeCitation.java) · domain.model.KnowledgeCitation — record KnowledgeCitation
- [KnowledgeDocument](../../../src/main/java/com/incidentiq/rag/domain/model/KnowledgeDocument.java) · domain.model.KnowledgeDocument — createNew, isDeleted, activateRevision, updateMetadata, markIndexingStarted, markIndexingFailed, markStale, setVerificationStatus, markDeleted, getId
- [KnowledgeDocumentVersion](../../../src/main/java/com/incidentiq/rag/domain/model/KnowledgeDocumentVersion.java) · domain.model.KnowledgeDocumentVersion — record KnowledgeDocumentVersion
- [KnowledgeSourceType](../../../src/main/java/com/incidentiq/rag/domain/model/KnowledgeSourceType.java) · domain.model.KnowledgeSourceType — fromString
- [ProjectRagSettings](../../../src/main/java/com/incidentiq/rag/domain/model/ProjectRagSettings.java) · domain.model.ProjectRagSettings — record ProjectRagSettings
- [RetrievalQuery](../../../src/main/java/com/incidentiq/rag/domain/model/RetrievalQuery.java) · domain.model.RetrievalQuery — record RetrievalQuery
- [RetrievalStrategy](../../../src/main/java/com/incidentiq/rag/domain/model/RetrievalStrategy.java) · domain.model.RetrievalStrategy — fromString
- [SearchResult](../../../src/main/java/com/incidentiq/rag/domain/model/SearchResult.java) · domain.model.SearchResult — record SearchResult
- [VerificationStatus](../../../src/main/java/com/incidentiq/rag/domain/model/VerificationStatus.java) · domain.model.VerificationStatus — fromString
- [IndexingTransitionPolicy](../../../src/main/java/com/incidentiq/rag/domain/policy/IndexingTransitionPolicy.java) · domain.policy.IndexingTransitionPolicy — validateTransition
- [ChecksumCalculator](../../../src/main/java/com/incidentiq/rag/domain/service/ChecksumCalculator.java) · domain.service.ChecksumCalculator — sha256Hex
- [DocumentSanitizer](../../../src/main/java/com/incidentiq/rag/domain/service/DocumentSanitizer.java) · domain.service.DocumentSanitizer — sanitizeAndBound, sanitizeSingleLine
- [IncidentKnowledgeSourceAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/config/IncidentKnowledgeSourceAdapter.java) · infrastructure.config.IncidentKnowledgeSourceAdapter — loadHistoricalIncident
- [RagConfigAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/config/RagConfigAdapter.java) · infrastructure.config.RagConfigAdapter — class RagConfigAdapter
- [RagHistoricalContextAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/config/RagHistoricalContextAdapter.java) · infrastructure.config.RagHistoricalContextAdapter — findSimilarHistoricalIncidents, retrieveKnowledgeForInvestigation
- [RagProperties](../../../src/main/java/com/incidentiq/rag/infrastructure/config/RagProperties.java) · infrastructure.config.RagProperties — isEnabled, setEnabled, getConsumer, getEmbedding, getChunking, getRetrieval, getIndexing, getDocuments, getEvaluation, getIndexingGroupId
- [SafeDocumentParserAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/document/parser/SafeDocumentParserAdapter.java) · infrastructure.document.parser.SafeDocumentParserAdapter — parse
- [EmbeddingResilienceGuard](../../../src/main/java/com/incidentiq/rag/infrastructure/embedding/config/EmbeddingResilienceGuard.java) · infrastructure.embedding.config.EmbeddingResilienceGuard — execute, validateVector, classifyException, circuitStateOf, isExecutorShutdown, destroy
- [OllamaEmbeddingAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/embedding/ollama/OllamaEmbeddingAdapter.java) · infrastructure.embedding.ollama.OllamaEmbeddingAdapter — supports, describeModel, embed, embedBatch
- [OpenAiEmbeddingAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/embedding/openai/OpenAiEmbeddingAdapter.java) · infrastructure.embedding.openai.OpenAiEmbeddingAdapter — supports, describeModel, embed, embedBatch
- [DeterministicEmbeddingTestAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/embedding/test/DeterministicEmbeddingTestAdapter.java) · infrastructure.embedding.test.DeterministicEmbeddingTestAdapter — setMode, reset, supports, describeModel, embed, embedBatch, encodeDeterministic
- [RagKafkaConfig](../../../src/main/java/com/incidentiq/rag/infrastructure/kafka/config/RagKafkaConfig.java) · infrastructure.kafka.config.RagKafkaConfig — ragKafkaListenerContainerFactory, ragIndexingWorkerExecutor
- [KafkaHistoricalIncidentConsumer](../../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaHistoricalIncidentConsumer.java) · infrastructure.kafka.consumer.KafkaHistoricalIncidentConsumer — onMessage
- [KafkaKnowledgeIndexingConsumer](../../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaKnowledgeIndexingConsumer.java) · infrastructure.kafka.consumer.KafkaKnowledgeIndexingConsumer — onMessage
- [OutboxRagEventPublisherAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/messaging/OutboxRagEventPublisherAdapter.java) · infrastructure.messaging.OutboxRagEventPublisherAdapter — publishIndexingRequested, publishIndexingCompleted, publishIndexingFailed, publishDocumentDeleted
- [MicrometerRagMetricsAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/metrics/MicrometerRagMetricsAdapter.java) · infrastructure.metrics.MicrometerRagMetricsAdapter — class MicrometerRagMetricsAdapter
- [JdbcKnowledgeRepositoryAdapter](../../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcKnowledgeRepositoryAdapter — insertDocument, updateDocumentWithExpectedVersion, findDocumentById, findActiveBySource, findActiveByChecksum, findDocumentsByProject, countDocumentsByProject, insertVersion, updateVersionStatus, findVersionById
- [BoundedIndexingWorkerScheduler](../../../src/main/java/com/incidentiq/rag/infrastructure/scheduler/BoundedIndexingWorkerScheduler.java) · infrastructure.scheduler.BoundedIndexingWorkerScheduler — pollAndRecover
- [KnowledgeController](../../../src/main/java/com/incidentiq/rag/infrastructure/web/controller/KnowledgeController.java) · infrastructure.web.controller.KnowledgeController — createDocument, uploadDocument, listDocuments, getDocument, updateDocument, deleteDocument, listVersions, listChunks, reindexDocument, verifyDocument
- [CreateKnowledgeDocumentRequest](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/request/CreateKnowledgeDocumentRequest.java) · infrastructure.web.dto.request.CreateKnowledgeDocumentRequest — record CreateKnowledgeDocumentRequest
- [SearchKnowledgeRequest](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/request/SearchKnowledgeRequest.java) · infrastructure.web.dto.request.SearchKnowledgeRequest — record SearchKnowledgeRequest
- [UpdateKnowledgeDocumentRequest](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/request/UpdateKnowledgeDocumentRequest.java) · infrastructure.web.dto.request.UpdateKnowledgeDocumentRequest — record UpdateKnowledgeDocumentRequest
- [UpdateProjectRagSettingsRequest](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/request/UpdateProjectRagSettingsRequest.java) · infrastructure.web.dto.request.UpdateProjectRagSettingsRequest — record UpdateProjectRagSettingsRequest
- [IndexingJobResponse](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/response/IndexingJobResponse.java) · infrastructure.web.dto.response.IndexingJobResponse — from
- [KnowledgeChunkResponse](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/response/KnowledgeChunkResponse.java) · infrastructure.web.dto.response.KnowledgeChunkResponse — from
- [KnowledgeDocumentIngestionResponse](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/response/KnowledgeDocumentIngestionResponse.java) · infrastructure.web.dto.response.KnowledgeDocumentIngestionResponse — from
- [KnowledgeDocumentResponse](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/response/KnowledgeDocumentResponse.java) · infrastructure.web.dto.response.KnowledgeDocumentResponse — from
- [KnowledgeDocumentVersionResponse](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/response/KnowledgeDocumentVersionResponse.java) · infrastructure.web.dto.response.KnowledgeDocumentVersionResponse — from
- [KnowledgeSearchApiResponse](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/response/KnowledgeSearchApiResponse.java) · infrastructure.web.dto.response.KnowledgeSearchApiResponse — from, SearchResultItem
- [KnowledgeStatisticsResponse](../../../src/main/java/com/incidentiq/rag/infrastructure/web/dto/response/KnowledgeStatisticsResponse.java) · infrastructure.web.dto.response.KnowledgeStatisticsResponse — from, ProjectRagSettingsResponse
