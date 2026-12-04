package com.incidentiq.detection.application.port.out;

import com.incidentiq.detection.domain.model.DetectionWindow;
import java.time.Instant;
import java.util.UUID;

public interface DetectionObservationRepositoryPort {

    boolean insertIfAbsent(
            UUID ruleId,
            int ruleRevision,
            String groupingFingerprint,
            String dedupKey,
            UUID projectId,
            UUID serviceId,
            String environment,
            UUID sourceLogId,
            String sourceEventId,
            String sanitizedSummary,
            Instant occurredAt,
            boolean isSample,
            boolean isError,
            boolean isLatencyViolation,
            Long durationMs
    );

    DetectionWindow aggregateWindow(
            UUID ruleId,
            int ruleRevision,
            String groupingFingerprint,
            Instant windowStart,
            Instant windowEnd,
            int maxEvidenceSnapshots
    );

    boolean hasRecentServiceActivity(
            UUID ruleId,
            UUID projectId,
            UUID serviceId,
            String environment,
            Instant windowStart,
            Instant windowEnd
    );

    int deleteOlderThanBatch(Instant cutoff, int batchSize);
}
