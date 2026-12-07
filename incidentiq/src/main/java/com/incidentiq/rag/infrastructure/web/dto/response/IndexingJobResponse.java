package com.incidentiq.rag.infrastructure.web.dto.response;

import com.incidentiq.rag.domain.model.IndexingJob;
import java.time.Instant;
import java.util.UUID;

public record IndexingJobResponse(
        UUID jobId,
        UUID projectId,
        UUID documentId,
        UUID documentVersionId,
        String status,
        int attemptCount,
        int maxAttempts,
        int totalChunks,
        int indexedChunks,
        String failureCode,
        String sanitizedErrorSummary,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        String statusUrl,
        long version
) {
    public static IndexingJobResponse from(IndexingJob j) {
        String url = "/api/v1/projects/" + j.getProjectId() + "/knowledge/indexing-jobs/" + j.getId();
        return new IndexingJobResponse(
                j.getId(), j.getProjectId(), j.getDocumentId(), j.getDocumentVersionId(),
                j.getStatus().name(), j.getAttemptCount(), j.getMaxAttempts(),
                j.getTotalChunks(), j.getIndexedChunks(), j.getFailureCode(),
                j.getSanitizedErrorSummary(), j.getCreatedAt(), j.getStartedAt(), j.getCompletedAt(),
                url, j.getVersion()
        );
    }
}
