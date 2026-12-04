package com.incidentiq.messaging.application.port.out;

import com.incidentiq.messaging.domain.model.OutboxEvent;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxRepositoryPort {

    void insertIgnoreConflicts(List<OutboxEvent> events);

    Optional<OutboxEvent> findById(UUID id);

    List<OutboxEvent> claimPendingBatch(
            String workerId,
            UUID claimToken,
            Instant now,
            Instant leaseUntil,
            int limit
    );

    boolean markPublished(UUID id, UUID claimToken, Instant publishedAt);

    boolean scheduleRetry(
            UUID id,
            UUID claimToken,
            int newAttemptCount,
            Instant nextAttemptAt,
            String sanitizedError
    );

    boolean markFailed(UUID id, UUID claimToken, int newAttemptCount, String sanitizedError);

    int recoverExpiredClaims(Instant now, int maxAttempts, int batchSize);

    Optional<OutboxEvent> prepareFailedForReplay(UUID id, int maxReplayCount, Instant now);

    int deletePublishedOlderThanBatch(Instant cutoff, int batchSize);

    QueueStats loadQueueStats();

    record QueueStats(
            long pendingCount,
            long processingCount,
            long failedCount,
            Instant oldestPendingCreatedAt
    ) {
    }
}
