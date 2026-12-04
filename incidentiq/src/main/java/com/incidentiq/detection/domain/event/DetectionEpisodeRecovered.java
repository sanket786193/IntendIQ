package com.incidentiq.detection.domain.event;

import java.time.Instant;
import java.util.UUID;

public record DetectionEpisodeRecovered(
        UUID candidateId,
        UUID episodeId,
        UUID ruleId,
        UUID projectId,
        UUID serviceId,
        String environment,
        String recoveryReason,
        Instant recoveredAt
) {
}
