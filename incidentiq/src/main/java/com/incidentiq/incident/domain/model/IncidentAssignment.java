package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.UUID;

public record IncidentAssignment(
        UUID id,
        UUID incidentId,
        UUID previousAssigneeId,
        UUID newAssigneeId,
        UUID assignedBy,
        String reason,
        Instant assignedAt
) {
}
