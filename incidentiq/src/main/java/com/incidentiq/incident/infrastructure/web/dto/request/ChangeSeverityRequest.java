package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangeSeverityRequest(
        @NotBlank(message = "severity is required") String severity,
        @NotBlank(message = "reason is required") @Size(max = 1000) String reason,
        Long expectedVersion
) {
}
