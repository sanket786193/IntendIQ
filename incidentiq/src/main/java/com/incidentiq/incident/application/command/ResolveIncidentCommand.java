package com.incidentiq.incident.application.command;

import com.incidentiq.incident.domain.model.ResolutionCategory;
import com.incidentiq.incident.domain.model.RootCauseStatus;
import java.util.UUID;

public record ResolveIncidentCommand(
        UUID projectId,
        UUID incidentId,
        UUID actingUserId,
        String summary,
        String rootCause,
        RootCauseStatus rootCauseStatus,
        ResolutionCategory resolutionCategory,
        String remediationActions,
        String preventionRecommendations,
        boolean followUpRequired,
        Long expectedVersion
) {
}
