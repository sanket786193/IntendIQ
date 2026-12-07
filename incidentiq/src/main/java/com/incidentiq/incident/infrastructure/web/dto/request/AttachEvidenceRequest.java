package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record AttachEvidenceRequest(
        @NotBlank(message = "evidenceType is required") String evidenceType,
        @NotBlank(message = "sourceResourceId is required") @Size(max = 128) String sourceResourceId,
        @Size(max = 500) String summary,
        Instant sourceTimestamp
) {
}
