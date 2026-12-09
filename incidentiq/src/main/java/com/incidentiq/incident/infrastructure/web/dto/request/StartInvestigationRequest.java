package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;

public record StartInvestigationRequest(
        @Size(max = 10000) String investigationSummary,
        @Size(max = 10000) String suspectedCause,
        Long expectedVersion
) {
}
