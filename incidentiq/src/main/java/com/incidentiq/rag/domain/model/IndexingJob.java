package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import com.incidentiq.rag.domain.exception.RagVersionConflictException;
import com.incidentiq.rag.domain.policy.IndexingTransitionPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Durable asynchronous indexing job aggregate with leasing and optimistic locking.
 */
public final class IndexingJob {

    private final UUID id;
    private final UUID projectId;
    private final UUID documentId;
    private final UUID documentVersionId;
    private final UUID triggerEventId;
    private IndexingJobStatus status;
    private int attemptCount;
    private final int maxAttempts;
    private Instant nextAttemptAt;
    private String claimedBy;
    private UUID claimToken;
    private Instant claimedUntil;
    private int totalChunks;
    private int indexedChunks;
    private String failureCode;
    private String sanitizedErrorSummary;
    private final Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private final long version;

    public IndexingJob(
            UUID id,
            UUID projectId,
            UUID documentId,
            UUID documentVersionId,
            UUID triggerEventId,
            IndexingJobStatus status,
            int attemptCount,
            int maxAttempts,
            Instant nextAttemptAt,
            String claimedBy,
            UUID claimToken,
            Instant claimedUntil,
            int totalChunks,
            int indexedChunks,
            String failureCode,
            String sanitizedErrorSummary,
            Instant createdAt,
            Instant startedAt,
            Instant completedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "job id must not be null");
        this.projectId = Objects.requireNonNull(projectId, "projectId must not be null");
        this.documentId = Objects.requireNonNull(documentId, "documentId must not be null");
        this.documentVersionId = Objects.requireNonNull(documentVersionId, "documentVersionId must not be null");
        this.triggerEventId = triggerEventId;
        this.status = Objects.requireNonNull(status, "status must not be null");
        if (attemptCount < 0 || maxAttempts < 1) {
            throw new InvalidRagInputException("Invalid attempt bounds");
        }
        this.attemptCount = attemptCount;
        this.maxAttempts = maxAttempts;
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt, "nextAttemptAt must not be null");
        this.claimedBy = claimedBy;
        this.claimToken = claimToken;
        this.claimedUntil = claimedUntil;
        this.totalChunks = totalChunks;
        this.indexedChunks = indexedChunks;
        this.failureCode = failureCode;
        this.sanitizedErrorSummary = sanitizedErrorSummary;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.version = version;
    }

    public static IndexingJob createQueued(
            UUID id,
            UUID projectId,
            UUID documentId,
            UUID documentVersionId,
            UUID triggerEventId,
            int maxAttempts,
            Instant now
    ) {
        return new IndexingJob(
                id, projectId, documentId, documentVersionId, triggerEventId,
                IndexingJobStatus.QUEUED, 0, maxAttempts, now,
                null, null, null, 0, 0, null, null, now, null, null, 0L
        );
    }

    public void claim(String workerId, UUID token, Instant leaseUntil, Instant now) {
        if (workerId == null || workerId.isBlank()) {
            throw new InvalidRagInputException("workerId must not be blank");
        }
        Objects.requireNonNull(token, "claimToken must not be null");
        Objects.requireNonNull(leaseUntil, "leaseUntil must not be null");
        IndexingTransitionPolicy.validateTransition(this.status, IndexingJobStatus.RUNNING);
        this.status = IndexingJobStatus.RUNNING;
        this.attemptCount += 1;
        this.claimedBy = workerId;
        this.claimToken = token;
        this.claimedUntil = leaseUntil;
        if (this.startedAt == null) {
            this.startedAt = now;
        }
    }

    public void updateProgress(UUID expectedToken, int totalChunks, int indexedChunks) {
        verifyLease(expectedToken);
        this.totalChunks = Math.max(0, totalChunks);
        this.indexedChunks = Math.max(0, indexedChunks);
    }

    public void markCompleted(UUID expectedToken, int totalChunks, Instant now) {
        verifyLease(expectedToken);
        IndexingTransitionPolicy.validateTransition(this.status, IndexingJobStatus.COMPLETED);
        this.status = IndexingJobStatus.COMPLETED;
        this.totalChunks = Math.max(0, totalChunks);
        this.indexedChunks = Math.max(0, totalChunks);
        this.completedAt = now;
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
        this.failureCode = null;
        this.sanitizedErrorSummary = null;
    }

    public void scheduleRetry(UUID expectedToken, String failureCode, String errorSummary, Instant nextAttemptAt) {
        verifyLease(expectedToken);
        if (this.attemptCount >= this.maxAttempts) {
            throw new RagVersionConflictException("Max attempts exhausted; cannot schedule retry");
        }
        IndexingTransitionPolicy.validateTransition(this.status, IndexingJobStatus.RETRY_SCHEDULED);
        this.status = IndexingJobStatus.RETRY_SCHEDULED;
        this.failureCode = failureCode;
        this.sanitizedErrorSummary = errorSummary;
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt, "nextAttemptAt must not be null");
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    public void markFailed(UUID expectedToken, String failureCode, String errorSummary, Instant now) {
        verifyLease(expectedToken);
        IndexingTransitionPolicy.validateTransition(this.status, IndexingJobStatus.FAILED);
        this.status = IndexingJobStatus.FAILED;
        this.failureCode = failureCode;
        this.sanitizedErrorSummary = errorSummary;
        this.completedAt = now;
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    public void cancel(Instant now, String reason) {
        if (this.status == IndexingJobStatus.CANCELLED) {
            return;
        }
        IndexingTransitionPolicy.validateTransition(this.status, IndexingJobStatus.CANCELLED);
        this.status = IndexingJobStatus.CANCELLED;
        this.failureCode = "CANCELLED_BY_USER";
        this.sanitizedErrorSummary = reason != null ? reason : "Cancelled by authorized user";
        this.completedAt = now;
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    public void recoverExpiredLease(Instant now, Instant nextAttemptAt) {
        if (this.status != IndexingJobStatus.RUNNING) {
            throw new RagVersionConflictException("Only RUNNING indexing jobs can recover expired leases");
        }
        if (this.attemptCount >= this.maxAttempts) {
            IndexingTransitionPolicy.validateTransition(this.status, IndexingJobStatus.FAILED);
            this.status = IndexingJobStatus.FAILED;
            this.failureCode = "LEASE_EXPIRED_MAX_ATTEMPTS";
            this.sanitizedErrorSummary = "Worker lease expired after reaching maximum retry attempts";
            this.completedAt = now;
        } else {
            IndexingTransitionPolicy.validateTransition(this.status, IndexingJobStatus.RETRY_SCHEDULED);
            this.status = IndexingJobStatus.RETRY_SCHEDULED;
            this.nextAttemptAt = nextAttemptAt;
            this.failureCode = "LEASE_EXPIRED";
            this.sanitizedErrorSummary = "Worker lease expired; rescheduled for recovery";
        }
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    private void verifyLease(UUID expectedToken) {
        if (this.claimToken == null || !this.claimToken.equals(expectedToken)) {
            throw new RagVersionConflictException("Stale or missing indexing claim token");
        }
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getDocumentId() { return documentId; }
    public UUID getDocumentVersionId() { return documentVersionId; }
    public UUID getTriggerEventId() { return triggerEventId; }
    public IndexingJobStatus getStatus() { return status; }
    public int getAttemptCount() { return attemptCount; }
    public int getMaxAttempts() { return maxAttempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getClaimedBy() { return claimedBy; }
    public UUID getClaimToken() { return claimToken; }
    public Instant getClaimedUntil() { return claimedUntil; }
    public int getTotalChunks() { return totalChunks; }
    public int getIndexedChunks() { return indexedChunks; }
    public String getFailureCode() { return failureCode; }
    public String getSanitizedErrorSummary() { return sanitizedErrorSummary; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public long getVersion() { return version; }
}
