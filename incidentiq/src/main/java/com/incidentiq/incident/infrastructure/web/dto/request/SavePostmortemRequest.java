package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SavePostmortemRequest(
        @NotBlank(message = "summary is required") @Size(max = 10000) String summary,
        @Size(max = 10000) String impactDescription,
        @Size(max = 10000) String rootCause,
        @Size(max = 10000) String contributingFactors,
        @Size(max = 10000) String detectionEffectiveness,
        @Size(max = 10000) String mitigationActions,
        @Size(max = 10000) String resolutionActions,
        @Size(max = 10000) String lessonsLearned,
        @Size(max = 25) List<@Size(max = 500) String> preventiveActions,
        UUID followUpOwner,
        LocalDate followUpDueDate,
        String status,
        Long expectedVersion
) {
}
