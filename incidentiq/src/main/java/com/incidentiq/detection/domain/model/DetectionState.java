package com.incidentiq.detection.domain.model;

import java.time.Instant;
import java.util.UUID;

public record DetectionState(
        UUID id,
        UUID ruleId,
        int ruleRevision,
        UUID projectId,
        UUID serviceId,
        String environment,
        String groupingFingerprint,
        UUID activeEpisodeId,
        DetectionStateStatus currentState,
        Instant lastEvaluationAt,
        Instant lastObservationAt,
        Instant lastEmittedAt,
        Instant recoveryCandidateSince,
        long version
) {
    public boolean isInCooldown(Instant now, int cooldownSeconds) {
        return lastEmittedAt != null
                && cooldownSeconds > 0
                && now.isBefore(lastEmittedAt.plusSeconds(cooldownSeconds));
    }
}
