package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.domain.model.IncidentAssignment;
import java.time.Instant;
import java.util.UUID;

public record IncidentAssignmentResponse(
        UUID id,
        UUID incidentId,
        UUID previousAssigneeId,
        UUID newAssigneeId,
        UUID assignedBy,
        String reason,
        Instant assignedAt
) {
    public static IncidentAssignmentResponse from(IncidentAssignment a) {
        return new IncidentAssignmentResponse(
                a.id(),
                a.incidentId(),
                a.previousAssigneeId(),
                a.newAssigneeId(),
                a.assignedBy(),
                a.reason(),
                a.assignedAt()
        );
    }
}
