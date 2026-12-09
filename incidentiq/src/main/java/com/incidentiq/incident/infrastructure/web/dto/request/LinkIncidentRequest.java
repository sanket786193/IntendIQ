package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record LinkIncidentRequest(
        @NotNull(message = "targetIncidentId is required") UUID targetIncidentId,
        @NotBlank(message = "relationshipType is required") String relationshipType,
        @Size(max = 1000) String reason
) {
}
