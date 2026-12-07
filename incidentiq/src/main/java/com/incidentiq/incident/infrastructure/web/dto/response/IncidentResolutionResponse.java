package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.domain.model.IncidentResolution;
import java.time.Instant;
import java.util.UUID;

public record IncidentResolutionResponse(
        UUID id,
        UUID incidentId,
        UUID responseCycleId,
        String resolutionSummary,
        String rootCause,
        String rootCauseStatus,
        String resolutionCategory,
        String remediationActions,
        String preventionRecommendations,
        boolean followUpRequired,
        UUID resolvedBy,
        Instant resolvedAt
) {
    public static IncidentResolutionResponse from(IncidentResolution r) {
        return new IncidentResolutionResponse(
                r.id(), r.incidentId(), r.responseCycleId(), r.resolutionSummary(),
                r.rootCause(), r.rootCauseStatus().name(), r.resolutionCategory().name(),
                r.remediationActions(), r.preventionRecommendations(), r.followUpRequired(),
                r.resolvedBy(), r.resolvedAt()
        );
    }
}
