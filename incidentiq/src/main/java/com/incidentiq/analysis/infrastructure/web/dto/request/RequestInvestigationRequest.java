package com.incidentiq.analysis.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;

public record RequestInvestigationRequest(
        String investigationType,
        Boolean includeTimeline,
        Boolean includeRelatedTraceLogs,
        @Size(max = 1000) String reason,
        @Size(max = 128) String idempotencyKey
) {
}
