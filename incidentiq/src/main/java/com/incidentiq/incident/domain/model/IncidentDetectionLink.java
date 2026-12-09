package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.UUID;

public record IncidentDetectionLink(
        UUID id,
        UUID incidentId,
        UUID detectionCandidateId,
        UUID detectionEpisodeId,
        UUID detectionRuleId,
        Integer ruleRevision,
        String fingerprint,
        Instant associatedAt
) {
}
