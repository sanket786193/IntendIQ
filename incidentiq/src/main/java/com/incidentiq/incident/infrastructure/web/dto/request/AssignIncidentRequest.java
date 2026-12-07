package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record AssignIncidentRequest(
        @NotNull(message = "assigneeUserId is required") UUID assigneeUserId,
        @Size(max = 1000) String reason,
        Long expectedVersion
) {
}
