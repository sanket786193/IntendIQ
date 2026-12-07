package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.UUID;

public record IncidentResolution(
        UUID id,
        UUID incidentId,
        UUID responseCycleId,
        String resolutionSummary,
        String rootCause,
        RootCauseStatus rootCauseStatus,
        ResolutionCategory resolutionCategory,
        String remediationActions,
        String preventionRecommendations,
        boolean followUpRequired,
        UUID resolvedBy,
        Instant resolvedAt
) {
}
