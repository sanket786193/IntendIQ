package com.incidentiq.rag.domain.policy;

import com.incidentiq.rag.domain.exception.RagVersionConflictException;
import com.incidentiq.rag.domain.model.IndexingJobStatus;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure domain state transition policy for durable RAG indexing jobs.
 */
public final class IndexingTransitionPolicy {

    private static final Map<IndexingJobStatus, Set<IndexingJobStatus>> ALLOWED = new EnumMap<>(IndexingJobStatus.class);

    static {
        ALLOWED.put(IndexingJobStatus.QUEUED, EnumSet.of(IndexingJobStatus.RUNNING, IndexingJobStatus.CANCELLED));
        ALLOWED.put(IndexingJobStatus.RUNNING, EnumSet.of(
                IndexingJobStatus.COMPLETED, IndexingJobStatus.RETRY_SCHEDULED, IndexingJobStatus.FAILED, IndexingJobStatus.CANCELLED
        ));
        ALLOWED.put(IndexingJobStatus.RETRY_SCHEDULED, EnumSet.of(IndexingJobStatus.RUNNING, IndexingJobStatus.CANCELLED));
        ALLOWED.put(IndexingJobStatus.COMPLETED, EnumSet.noneOf(IndexingJobStatus.class));
        ALLOWED.put(IndexingJobStatus.FAILED, EnumSet.noneOf(IndexingJobStatus.class));
        ALLOWED.put(IndexingJobStatus.CANCELLED, EnumSet.noneOf(IndexingJobStatus.class));
    }

    private IndexingTransitionPolicy() {
    }

    public static void validateTransition(IndexingJobStatus from, IndexingJobStatus to) {
        Set<IndexingJobStatus> next = ALLOWED.getOrDefault(from, Set.of());
        if (!next.contains(to)) {
            throw new RagVersionConflictException(
                    "Invalid indexing job transition from " + from + " to " + to
            );
        }
    }
}
