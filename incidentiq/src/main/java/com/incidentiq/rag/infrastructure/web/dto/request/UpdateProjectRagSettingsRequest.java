package com.incidentiq.rag.infrastructure.web.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UpdateProjectRagSettingsRequest(
        Boolean ragEnabled,
        Boolean autoIndexIncidents,
        String defaultStrategy,
        @Min(1) @Max(20) Integer topK
) {
}
