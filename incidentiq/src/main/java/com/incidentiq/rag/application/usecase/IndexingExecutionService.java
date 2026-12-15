package com.incidentiq.rag.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.rag.application.chunking.ChunkingStrategy;
import com.incidentiq.rag.application.port.in.ExecuteIndexingUseCase;
import com.incidentiq.rag.application.port.out.EmbeddingProviderPort;
import com.incidentiq.rag.application.port.out.EmbeddingProviderPort.EmbeddingResult;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort.ChunkWithEmbedding;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.application.port.out.RagEventPublisherPort;
import com.incidentiq.rag.application.port.out.RagMetricsPort;
import com.incidentiq.rag.domain.event.RagLifecycleDomainEvent;
import com.incidentiq.rag.domain.exception.EmbeddingProviderException;
import com.incidentiq.rag.domain.exception.IndexingJobNotFoundException;
import com.incidentiq.rag.domain.exception.KnowledgeDocumentNotFoundException;
import com.incidentiq.rag.domain.exception.RagVersionConflictException;
import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.DocumentVersionStatus;
import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.IndexingJobStatus;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;
import com.incidentiq.rag.domain.service.DocumentSanitizer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Durable 3-phase RAG indexing worker:
 * <ol>
 *   <li>Transaction A (scheduling/claim): claim job lease with SKIP LOCKED (no external calls)</li>
 *   <li>External Phase: chunk document, resolve cached or batch-generated embeddings (no DB lock)</li>
 *   <li>Transaction B/C: idempotent chunk/embedding batch persistence & atomic revision activation</li>
 * </ol>
 */
@Service
public class IndexingExecutionService implements ExecuteIndexingUseCase {

    private static final Logger log = LoggerFactory.getLogger(IndexingExecutionService.class);
    private static final UUID SYSTEM_ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final KnowledgeRepositoryPort repository;
    private final ChunkingStrategy chunkingStrategy;
    private final List<EmbeddingProviderPort> embeddingProviders;
    private final ProjectAccessPort projectAccessPort;
    private final RagEventPublisherPort eventPublisher;
    private final RagConfigPort config;
    private final RagMetricsPort metrics;
    private final RecordResourceAuditUseCase auditUseCase;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public IndexingExecutionService(
            KnowledgeRepositoryPort repository,
            ChunkingStrategy chunkingStrategy,
            List<EmbeddingProviderPort> embeddingProviders,
            ProjectAccessPort projectAccessPort,
            RagEventPublisherPort eventPublisher,
            RagConfigPort config,
            RagMetricsPort metrics,
            RecordResourceAuditUseCase auditUseCase,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this.repository = repository;
        this.chunkingStrategy = chunkingStrategy;
        this.embeddingProviders = embeddingProviders;
        this.projectAccessPort = projectAccessPort;
        this.eventPublisher = eventPublisher;
        this.config = config;
        this.metrics = metrics;
        this.auditUseCase = auditUseCase;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    @Override
    public int processPendingBatch(String workerId) {
        if (!config.isRagEnabled()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        UUID token = UUID.randomUUID();
        Instant leaseUntil = now.plus(config.indexingLeaseDuration());

        List<IndexingJob> claimed = transactionTemplate.execute(status ->
                repository.claimPendingBatch(workerId, token, now, leaseUntil, config.maxConcurrentIndexingJobs())
        );
        if (claimed == null || claimed.isEmpty()) {
            return 0;
        }
        for (IndexingJob job : claimed) {
            executeClaimed(job);
        }
        return claimed.size();
    }

    @Override
    public boolean executeJobById(UUID jobId, String workerId) {
        if (!config.isRagEnabled() || jobId == null) {
            return false;
        }
        Instant now = Instant.now(clock);
        UUID token = UUID.randomUUID();
        Instant leaseUntil = now.plus(config.indexingLeaseDuration());
        IndexingJob claimed = transactionTemplate.execute(status ->
                repository.claimSpecificJob(jobId, workerId, token, now, leaseUntil).orElse(null)
        );
        if (claimed == null) {
            return false;
        }
        executeClaimed(claimed);
        return true;
    }

    @Override
    public int recoverExpiredLeases() {
        Instant now = Instant.now(clock);
        Integer recovered = transactionTemplate.execute(status ->
                repository.recoverExpiredLeases(now, now.plusSeconds(2), 50));
        return recovered != null ? recovered : 0;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<IndexingJob> listJobs(UUID projectId, UUID documentIdFilter, UUID actingUserId, int page, int size) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        List<IndexingJob> items = repository.findIndexingJobsByProject(projectId, documentIdFilter, safePage, safeSize);
        long total = repository.countIndexingJobsByProject(projectId, documentIdFilter);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public IndexingJob getJob(UUID projectId, UUID jobId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        return repository.findIndexingJobById(projectId, jobId)
                .orElseThrow(() -> new IndexingJobNotFoundException("Indexing job not found"));
    }

    @Override
    @Transactional
    public IndexingJob cancelJob(UUID projectId, UUID jobId, UUID actingUserId, String reason) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.REINDEX_KNOWLEDGE
        );
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects cannot cancel indexing jobs");
        }
        IndexingJob job = repository.findIndexingJobById(projectId, jobId)
                .orElseThrow(() -> new IndexingJobNotFoundException("Indexing job not found"));
        long ver = job.getVersion();
        job.cancel(Instant.now(clock), DocumentSanitizer.sanitizeSingleLine(reason, 300));
        if (!repository.updateJobWithExpectedVersion(job, ver)) {
            throw new RagVersionConflictException("Indexing job modified concurrently");
        }
        return job;
    }

    @Override
    @Transactional
    public IndexingJob retryJob(UUID projectId, UUID jobId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.REINDEX_KNOWLEDGE
        );
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects cannot retry indexing jobs");
        }
        IndexingJob prior = repository.findIndexingJobById(projectId, jobId)
                .orElseThrow(() -> new IndexingJobNotFoundException("Indexing job not found"));
        if (prior.getStatus() != IndexingJobStatus.FAILED && prior.getStatus() != IndexingJobStatus.CANCELLED) {
            throw new RagVersionConflictException("Only FAILED or CANCELLED indexing jobs can be retried");
        }
        KnowledgeDocument doc = repository.findDocumentById(projectId, prior.getDocumentId())
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Document no longer exists"));
        KnowledgeDocumentVersion oldVer = repository.findVersionById(prior.getDocumentVersionId())
                .orElseThrow(() -> new IndexingJobNotFoundException("Source version missing"));

        Instant now = Instant.now(clock);
        EmbeddingProviderPort adapter = resolveProvider();
        EmbeddingModelDescriptor desc = adapter.describeModel();
        int nextRev = repository.findMaxRevision(doc.getId()) + 1;
        KnowledgeDocumentVersion nextVer = repository.insertVersion(new KnowledgeDocumentVersion(
                UUID.randomUUID(), projectId, doc.getId(), nextRev, oldVer.contentChecksum(),
                oldVer.rawFormat(), oldVer.sanitizedContent(), oldVer.sourceMetadata(),
                desc.modelKey(), desc.dimensions(), desc.preprocessingVersion(),
                DocumentVersionStatus.PENDING, now, null
        ));
        IndexingJob nextJob = repository.insertIndexingJob(IndexingJob.createQueued(
                UUID.randomUUID(), projectId, doc.getId(), nextVer.id(),
                null, config.indexingMaxAttempts(), now
        ));
        eventPublisher.publishIndexingRequested(new RagLifecycleDomainEvent(
                "KNOWLEDGE_INDEXING_REQUESTED", doc.getId(), nextVer.id(), nextJob.getId(),
                projectId, doc.getServiceId(), doc.getEnvironment(),
                nextVer.revision(), doc.getDocumentType().name(), doc.getSourceType().name(),
                0, desc.modelKey(), null, actingUserId, null, doc.getVersion(),
                MDC.get("correlationId"), null, now
        ));
        return nextJob;
    }

    private void executeClaimed(IndexingJob job) {
        UUID claimToken = job.getClaimToken();
        long startNanos = System.nanoTime();
        KnowledgeDocument docSnapshot = null;
        KnowledgeDocumentVersion verSnapshot = null;

        try {
            docSnapshot = repository.findDocumentById(job.getProjectId(), job.getDocumentId()).orElse(null);
            verSnapshot = repository.findVersionById(job.getDocumentVersionId()).orElse(null);

            if (docSnapshot == null || docSnapshot.isDeleted() || verSnapshot == null) {
                cancelDeletedDuringRun(job, claimToken);
                return;
            }

            transactionTemplate.executeWithoutResult(tx -> {
                repository.updateVersionStatus(job.getDocumentVersionId(), DocumentVersionStatus.INDEXING.name(), null);
                repository.findDocumentById(job.getProjectId(), job.getDocumentId()).ifPresent(d -> {
                    long ver = d.getVersion();
                    d.markIndexingStarted(Instant.now(clock));
                    repository.updateDocumentWithExpectedVersion(d, ver);
                });
            });

            Instant now = Instant.now(clock);
            List<DocumentChunk> chunks = chunkingStrategy.chunk(
                    docSnapshot,
                    verSnapshot.id(),
                    verSnapshot.revision(),
                    verSnapshot.sanitizedContent(),
                    config.chunkingMode(),
                    config.chunkTargetTokens(),
                    config.chunkOverlapTokens(),
                    config.maxChunkTokens(),
                    config.maxChunksPerDocument(),
                    now
            );
            if (chunks.isEmpty()) {
                throw new EmbeddingProviderException("EMPTY_DOCUMENT_CHUNKS", "No chunks produced from document", false, null, null);
            }

            EmbeddingProviderPort provider = resolveProvider();
            EmbeddingModelDescriptor desc = provider.describeModel();

            // Check DB embedding cache & invoke provider ONLY for uncached chunks in bounded batches
            List<ChunkWithEmbedding> prepared = new ArrayList<>(chunks.size());
            List<DocumentChunk> cacheMisses = new ArrayList<>();

            for (DocumentChunk chunk : chunks) {
                Optional<float[]> cached = repository.findCachedEmbedding(
                        docSnapshot.getProjectId(), chunk.contentChecksum(), desc.modelKey(), desc.preprocessingVersion()
                );
                if (cached.isPresent()) {
                    metrics.recordEmbeddingCacheHit();
                    prepared.add(new ChunkWithEmbedding(chunk, desc.modelKey(), desc.dimensions(), cached.get()));
                } else {
                    cacheMisses.add(chunk);
                }
            }

            int batchSize = Math.max(1, config.embeddingBatchSize());
            for (int i = 0; i < cacheMisses.size(); i += batchSize) {
                // Check cooperative cancel/delete between external batches
                KnowledgeDocument latestDoc = repository.findDocumentById(job.getProjectId(), job.getDocumentId()).orElse(null);
                IndexingJob latestJob = repository.findIndexingJobById(job.getProjectId(), job.getId()).orElse(null);
                if (latestDoc == null || latestDoc.isDeleted()
                        || latestJob == null || latestJob.getStatus() == IndexingJobStatus.CANCELLED
                        || !claimToken.equals(latestJob.getClaimToken())) {
                    return;
                }

                List<DocumentChunk> subBatch = cacheMisses.subList(i, Math.min(cacheMisses.size(), i + batchSize));
                List<String> texts = subBatch.stream().map(DocumentChunk::content).toList();

                long embStart = System.nanoTime();
                metrics.recordEmbeddingRequest(desc.provider().name());
                List<EmbeddingResult> embeddings = provider.embedBatch(texts);
                metrics.recordEmbeddingDuration(desc.provider().name(), Duration.ofNanos(System.nanoTime() - embStart));

                long batchTokens = 0L;
                String usageSource = "UNAVAILABLE";
                for (int j = 0; j < subBatch.size(); j++) {
                    DocumentChunk c = subBatch.get(j);
                    EmbeddingResult er = embeddings.get(j);
                    if (er.inputTokens() != null) {
                        batchTokens += er.inputTokens();
                    }
                    if (!"UNAVAILABLE".equals(er.usageSource())) {
                        usageSource = er.usageSource();
                    }
                    repository.saveCachedEmbedding(
                            docSnapshot.getProjectId(), c.contentChecksum(), desc.modelKey(),
                            desc.dimensions(), desc.preprocessingVersion(), er.vector(), Instant.now(clock)
                    );
                    prepared.add(new ChunkWithEmbedding(c, desc.modelKey(), desc.dimensions(), er.vector()));
                }
                if (batchTokens > 0) {
                    metrics.recordEmbeddingTokens(desc.provider().name(), batchTokens);
                }
                repository.insertEmbeddingUsage(
                        job.getId(), job.getProjectId(), "INDEXING", desc.provider().name(),
                        desc.modelName(), batchTokens > 0 ? batchTokens : null,
                        estimateCost(desc.provider(), batchTokens > 0 ? batchTokens : null), usageSource, Instant.now(clock)
                );
            }

            // Transaction B: Persist chunks + embeddings idempotently in batches & verify chunk completeness
            for (int i = 0; i < prepared.size(); i += batchSize) {
                List<ChunkWithEmbedding> persistBatch = prepared.subList(i, Math.min(prepared.size(), i + batchSize));
                transactionTemplate.executeWithoutResult(tx -> repository.insertChunksAndEmbeddingsBatch(persistBatch));
            }

            // Transaction C: Verify lease + deletion guard + activate revision atomically
            final int totalChunks = prepared.size();
            final String docChecksum = verSnapshot.contentChecksum();
            final EmbeddingModelDescriptor finalDesc = desc;
            final KnowledgeDocumentVersion finalVer = verSnapshot;

            transactionTemplate.executeWithoutResult(tx -> {
                IndexingJob currentJob = repository.findIndexingJobById(job.getProjectId(), job.getId()).orElse(null);
                KnowledgeDocument currentDoc = repository.findDocumentById(job.getProjectId(), job.getDocumentId()).orElse(null);
                if (currentJob == null || currentJob.getStatus() == IndexingJobStatus.CANCELLED
                        || !claimToken.equals(currentJob.getClaimToken())
                        || currentDoc == null || currentDoc.isDeleted()) {
                    return;
                }
                long chunkCount = repository.countChunksByVersionId(job.getProjectId(), job.getDocumentVersionId());
                if (chunkCount < totalChunks) {
                    throw new RagVersionConflictException("Chunk count completeness check failed before activation");
                }

                Instant commitNow = Instant.now(clock);
                UUID priorActiveVersionId = currentDoc.getActiveVersionId();
                long docExpectedVer = currentDoc.getVersion();
                currentDoc.activateRevision(finalVer.id(), docChecksum, currentDoc.getVerificationStatus(), commitNow);
                if (!repository.updateDocumentWithExpectedVersion(currentDoc, docExpectedVer)) {
                    throw new RagVersionConflictException("Concurrent update prevented activating document revision");
                }
                repository.updateVersionStatus(finalVer.id(), DocumentVersionStatus.INDEXED.name(), commitNow);
                if (priorActiveVersionId != null && !priorActiveVersionId.equals(finalVer.id())) {
                    repository.updateVersionStatus(priorActiveVersionId, DocumentVersionStatus.SUPERSEDED.name(), null);
                }

                long jobExpectedVer = currentJob.getVersion();
                currentJob.markCompleted(claimToken, totalChunks, commitNow);
                if (repository.updateJobWithLeaseCheck(currentJob, claimToken, jobExpectedVer)) {
                    eventPublisher.publishIndexingCompleted(new RagLifecycleDomainEvent(
                            "KNOWLEDGE_INDEXING_COMPLETED", currentDoc.getId(), finalVer.id(), currentJob.getId(),
                            currentDoc.getProjectId(), currentDoc.getServiceId(), currentDoc.getEnvironment(),
                            finalVer.revision(), currentDoc.getDocumentType().name(), currentDoc.getSourceType().name(),
                            totalChunks, finalDesc.modelKey(), null, SYSTEM_ACTOR_ID, null, currentDoc.getVersion(),
                            MDC.get("correlationId"), null, commitNow
                    ));
                    auditUseCase.record(
                            SYSTEM_ACTOR_ID, currentDoc.getProjectId(), currentDoc.getServiceId(),
                            ResourceAuditAction.KNOWLEDGE_INDEXING_COMPLETED, "KNOWLEDGE_DOCUMENT", currentDoc.getId(),
                            AuditOutcome.SUCCESS, Map.of("revision", finalVer.revision(), "chunks", totalChunks)
                    );
                    metrics.recordDocumentIndexed(currentDoc.getDocumentType().name());
                    metrics.recordIndexingDuration(Duration.ofNanos(System.nanoTime() - startNanos));
                }
            });
        } catch (Exception ex) {
            handleFailure(job, claimToken, docSnapshot, verSnapshot, ex);
        }
    }

    private void cancelDeletedDuringRun(IndexingJob job, UUID claimToken) {
        transactionTemplate.executeWithoutResult(tx -> repository.findIndexingJobById(job.getProjectId(), job.getId()).ifPresent(j -> {
            if (claimToken.equals(j.getClaimToken()) && j.getStatus() == IndexingJobStatus.RUNNING) {
                long ver = j.getVersion();
                j.cancel(Instant.now(clock), "Document deleted before indexing completed");
                repository.updateJobWithLeaseCheck(j, claimToken, ver);
            }
        }));
    }

    private void handleFailure(
            IndexingJob job,
            UUID claimToken,
            KnowledgeDocument docSnapshot,
            KnowledgeDocumentVersion verSnapshot,
            Exception ex
    ) {
        boolean retryable = false;
        String code = "INDEXING_ERROR";
        Duration retryAfter = null;
        if (ex instanceof EmbeddingProviderException epe) {
            retryable = epe.isRetryable();
            code = epe.getFailureCode();
            retryAfter = epe.getRetryAfter();
            metrics.recordEmbeddingFailure(config.embeddingProvider().name(), code);
        }

        final String resolvedCode = code;
        final String sanitizedError = DocumentSanitizer.sanitizeSingleLine(ex.getMessage(), 400);
        Instant now = Instant.now(clock);
        boolean shouldRetry = retryable && job.getAttemptCount() < job.getMaxAttempts();
        Instant nextAttemptAt = computeBackoff(job.getAttemptCount(), retryAfter, now);

        transactionTemplate.executeWithoutResult(tx -> {
            IndexingJob current = repository.findIndexingJobById(job.getProjectId(), job.getId()).orElse(null);
            if (current == null || current.getStatus() == IndexingJobStatus.CANCELLED
                    || !claimToken.equals(current.getClaimToken())) {
                return;
            }
            long expectedVer = current.getVersion();
            if (shouldRetry) {
                current.scheduleRetry(claimToken, resolvedCode, sanitizedError, nextAttemptAt);
                repository.updateJobWithLeaseCheck(current, claimToken, expectedVer);
            } else {
                current.markFailed(claimToken, resolvedCode, sanitizedError, now);
                if (repository.updateJobWithLeaseCheck(current, claimToken, expectedVer)) {
                    repository.updateVersionStatus(job.getDocumentVersionId(), DocumentVersionStatus.FAILED.name(), null);
                    repository.findDocumentById(job.getProjectId(), job.getDocumentId()).ifPresent(d -> {
                        long dv = d.getVersion();
                        d.markIndexingFailed(now);
                        repository.updateDocumentWithExpectedVersion(d, dv);
                    });
                    String docType = docSnapshot != null ? docSnapshot.getDocumentType().name() : "UNKNOWN";
                    String srcType = docSnapshot != null ? docSnapshot.getSourceType().name() : "UNKNOWN";
                    int rev = verSnapshot != null ? verSnapshot.revision() : 1;
                    eventPublisher.publishIndexingFailed(new RagLifecycleDomainEvent(
                            "KNOWLEDGE_INDEXING_FAILED", job.getDocumentId(), job.getDocumentVersionId(),
                            current.getId(), job.getProjectId(), docSnapshot != null ? docSnapshot.getServiceId() : null,
                            docSnapshot != null ? docSnapshot.getEnvironment() : null,
                            rev, docType, srcType, 0, null, resolvedCode, SYSTEM_ACTOR_ID, null,
                            docSnapshot != null ? docSnapshot.getVersion() : 0L, MDC.get("correlationId"), null, now
                    ));
                    auditUseCase.record(
                            SYSTEM_ACTOR_ID, job.getProjectId(), docSnapshot != null ? docSnapshot.getServiceId() : null,
                            ResourceAuditAction.KNOWLEDGE_INDEXING_FAILED, "KNOWLEDGE_DOCUMENT", job.getDocumentId(),
                            AuditOutcome.FAILURE, Map.of("failureCode", resolvedCode)
                    );
                    metrics.recordDocumentFailed(docType, resolvedCode);
                }
            }
        });
        log.warn("Indexing jobId={} failed code={} retryable={} willRetry={}", job.getId(), resolvedCode, retryable, shouldRetry);
    }

    private Instant computeBackoff(int attemptCount, Duration retryAfter, Instant now) {
        long baseMs = Math.max(100L, config.indexingInitialBackoff().toMillis());
        long maxMs = Math.max(baseMs, config.indexingMaxBackoff().toMillis());
        long expMs = (long) (baseMs * Math.pow(2.0d, Math.max(0, attemptCount - 1)));
        long jitter = ThreadLocalRandom.current().nextLong(50L, Math.max(100L, baseMs / 2));
        long delay = Math.min(maxMs, expMs + jitter);
        if (retryAfter != null && retryAfter.toMillis() > delay) {
            delay = Math.min(maxMs, retryAfter.toMillis());
        }
        return now.plusMillis(delay);
    }

    private BigDecimal estimateCost(EmbeddingProviderType provider, Long inputTokens) {
        if (provider == EmbeddingProviderType.OLLAMA || provider == EmbeddingProviderType.TEST) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        if (inputTokens == null) {
            return null;
        }
        return BigDecimal.valueOf(inputTokens)
                .divide(BigDecimal.valueOf(1000), 8, RoundingMode.HALF_UP)
                .multiply(config.openAiEmbeddingInputCostPer1kUsd())
                .setScale(6, RoundingMode.HALF_UP);
    }

    private EmbeddingProviderPort resolveProvider() {
        EmbeddingProviderType selected = config.embeddingProvider();
        return embeddingProviders.stream()
                .filter(p -> p.supports(selected))
                .findFirst()
                .orElseThrow(() -> new EmbeddingProviderException(
                        "UNSUPPORTED_EMBEDDING_PROVIDER",
                        "No embedding adapter registered for provider " + selected,
                        false, null, null
                ));
    }
}
