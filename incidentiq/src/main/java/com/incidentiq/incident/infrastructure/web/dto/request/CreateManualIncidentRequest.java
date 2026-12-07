package com.incidentiq.incident.infrastructure.web.dto.request;

import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateManualIncidentRequest(
        @NotNull(message = "serviceId is required") UUID serviceId,
        @NotBlank(message = "title is required") @Size(max = 255) String title,
        @Size(max = 10000) String description,
        @NotBlank(message = "severity is required") String severity,
        Instant firstObservedAt,
        @Size(max = 128) String idempotencyKey,
        @Size(max = 20) List<@Valid EvidenceRefRequest> evidenceRefs
) {
    public IncidentSeverity toSeverity() {
        return IncidentSeverity.fromString(severity);
    }

    public record EvidenceRefRequest(
            @NotBlank String evidenceType,
            @NotBlank @Size(max = 128) String sourceResourceId,
            @Size(max = 500) String summary
    ) {
        public IncidentEvidenceType toEvidenceType() {
            return IncidentEvidenceType.fromString(evidenceType);
        }
    }
}
