package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MitigateIncidentRequest(
        @NotBlank(message = "summary is required") @Size(max = 10000) String summary,
        Long expectedVersion
) {
}
