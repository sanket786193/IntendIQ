package com.incidentiq.detection.application.query;

import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import java.time.Instant;
import java.util.UUID;

public record ListDetectionCandidatesQuery(
        UUID projectId,
        UUID actingUserId,
        UUID serviceId,
        String environment,
        IncidentSeverity severity,
        UUID ruleId,
        EpisodeState state,
        String fingerprint,
        Instant startTime,
        Instant endTime,
        int page,
        int size
) {
}
