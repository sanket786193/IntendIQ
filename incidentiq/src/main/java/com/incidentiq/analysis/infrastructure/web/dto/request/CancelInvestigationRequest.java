package com.incidentiq.analysis.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;

public record CancelInvestigationRequest(
        @Size(max = 500) String reason
) {
}
