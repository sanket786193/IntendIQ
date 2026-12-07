package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResolveIncidentRequest(
        @NotBlank(message = "summary is required") @Size(max = 10000) String summary,
        @Size(max = 10000) String rootCause,
        String rootCauseStatus,
        String resolutionCategory,
        @Size(max = 10000) String remediationActions,
        @Size(max = 10000) String preventionRecommendations,
        Boolean followUpRequired,
        Long expectedVersion
) {
}
