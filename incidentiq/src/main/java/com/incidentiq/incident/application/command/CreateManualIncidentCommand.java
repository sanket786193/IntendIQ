package com.incidentiq.incident.application.command;

import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateManualIncidentCommand(
        UUID projectId,
        UUID actingUserId,
        UUID serviceId,
        String title,
        String description,
        IncidentSeverity severity,
        Instant firstObservedAt,
        String idempotencyKey,
        List<EvidenceRef> evidenceRefs
) {
    public record EvidenceRef(
            IncidentEvidenceType evidenceType,
            String sourceResourceId,
            String summary
    ) {
    }
}
