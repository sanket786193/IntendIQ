package com.incidentiq.incident.application.query;

import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentSource;
import com.incidentiq.incident.domain.model.IncidentStatus;
import java.time.Instant;
import java.util.UUID;

public record ListIncidentsQuery(
        UUID projectId,
        UUID actingUserId,
        IncidentStatus status,
        IncidentSeverity severity,
        UUID serviceId,
        String environment,
        UUID assignedTo,
        Boolean unassignedOnly,
        IncidentSource source,
        UUID detectionRuleId,
        Instant createdFrom,
        Instant createdTo,
        Instant resolvedFrom,
        Instant resolvedTo,
        String reference,
        String keyword,
        Boolean reopenedOnly,
        String sortBy,
        String sortDirection,
        String cursor,
        int page,
        int limit
) {
}
