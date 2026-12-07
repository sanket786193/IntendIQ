package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;

public record UnassignIncidentRequest(
        @Size(max = 1000) String reason,
        Long expectedVersion
) {
}
