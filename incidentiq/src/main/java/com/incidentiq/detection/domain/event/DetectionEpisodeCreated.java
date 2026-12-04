package com.incidentiq.detection.domain.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DetectionEpisodeCreated(
        UUID candidateId,
        UUID episodeId,
        UUID ruleId,
        int ruleRevision,
        UUID projectId,
        UUID serviceId,
        String environment,
        String fingerprint,
        String severity,
        String ruleType,
        double observedValue,
        double threshold,
        int windowSeconds,
        List<UUID> evidenceLogIds,
        String correlationId,
        String traceId,
        Instant detectedAt
) {
}
