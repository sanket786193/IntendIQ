package com.incidentiq.rag.application.port.out;

import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.KnowledgeCitation;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;
import com.incidentiq.rag.domain.model.KnowledgeSourceType;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KnowledgeRepositoryPort {

    KnowledgeDocument insertDocument(KnowledgeDocument document);

    boolean updateDocumentWithExpectedVersion(KnowledgeDocument document, long expectedVersion);

    Optional<KnowledgeDocument> findDocumentById(UUID projectId, UUID documentId);

    Optional<KnowledgeDocument> findActiveBySource(UUID projectId, KnowledgeSourceType sourceType, String sourceResourceId);

    Optional<KnowledgeDocument> findActiveByChecksum(UUID projectId, DocumentType documentType, String checksum);

    List<KnowledgeDocument> findDocumentsByProject(UUID projectId, DocumentType typeFilter, String statusFilter, int page, int size);

    long countDocumentsByProject(UUID projectId, DocumentType typeFilter, String statusFilter);

    KnowledgeDocumentVersion insertVersion(KnowledgeDocumentVersion version);

    void updateVersionStatus(UUID versionId, String status, Instant indexedAt);

    Optional<KnowledgeDocumentVersion> findVersionById(UUID versionId);

    List<KnowledgeDocumentVersion> findVersionsByDocumentId(UUID projectId, UUID documentId);

    int findMaxRevision(UUID documentId);

    void insertChunksAndEmbeddingsBatch(List<ChunkWithEmbedding> batch);

    List<DocumentChunk> findChunksByVersionId(UUID projectId, UUID documentVersionId, int page, int size);

    long countChunksByVersionId(UUID projectId, UUID documentVersionId);

    void deleteChunksAndEmbeddingsByDocumentId(UUID documentId);

    Optional<float[]> findCachedEmbedding(
            UUID projectId, String contentChecksum, String embeddingModelKey, String preprocessingVersion
    );

    void saveCachedEmbedding(
            UUID projectId, String contentChecksum, String embeddingModelKey,
            int dimensions, String preprocessingVersion, float[] embedding, Instant now
    );

    IndexingJob insertIndexingJob(IndexingJob job);

    Optional<IndexingJob> findIndexingJobById(UUID projectId, UUID jobId);

    List<IndexingJob> findIndexingJobsByProject(UUID projectId, UUID documentIdFilter, int page, int size);

    long countIndexingJobsByProject(UUID projectId, UUID documentIdFilter);

    long countQueuedOrRunningJobs();

    List<IndexingJob> claimPendingBatch(String workerId, UUID claimToken, Instant now, Instant leaseUntil, int limit);

    Optional<IndexingJob> claimSpecificJob(UUID jobId, String workerId, UUID claimToken, Instant now, Instant leaseUntil);

    int recoverExpiredLeases(Instant now, Instant nextAttemptAt, int batchSize);

    boolean updateJobWithLeaseCheck(IndexingJob job, UUID expectedClaimToken, long expectedVersion);

    boolean updateJobWithExpectedVersion(IndexingJob job, long expectedVersion);

    void cancelPendingJobsForDocument(UUID documentId, Instant now, String reason);

    void insertEmbeddingUsage(
            UUID indexingJobId, UUID projectId, String operationType,
            String provider, String modelName, Long inputTokens,
            BigDecimal estimatedCost, String usageSource, Instant now
    );

    void saveRetrievalRecordAndCitations(
            UUID retrievalRecordId, UUID investigationJobId, UUID projectId,
            String queryHash, String strategy, int retrievedCount,
            int semanticHits, int keywordHits, boolean degradedMode,
            long durationMs, List<KnowledgeCitation> citations, Instant now
    );

    Optional<ProjectRagSettings> findProjectSettings(UUID projectId);

    ProjectRagSettings upsertProjectSettings(ProjectRagSettings settings);

    KnowledgeStatisticsSummary getProjectStatistics(UUID projectId);

    record ChunkWithEmbedding(
            DocumentChunk chunk,
            String embeddingModelKey,
            int dimensions,
            float[] embedding
    ) {
    }

    record KnowledgeStatisticsSummary(
            long totalDocuments,
            long indexedDocuments,
            long staleDocuments,
            long pendingOrIndexingJobs,
            long failedJobs,
            long totalActiveChunks,
            long totalRetrievalQueries,
            long totalEmbeddingInputTokens
    ) {
    }
}
