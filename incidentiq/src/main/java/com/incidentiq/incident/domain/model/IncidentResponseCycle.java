package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.UUID;

public record IncidentResponseCycle(
        UUID id,
        UUID incidentId,
        int cycleNumber,
        Instant openedAt,
        Instant acknowledgedAt,
        Instant mitigatedAt,
        Instant resolvedAt
) {
    public IncidentResponseCycle acknowledge(Instant at) {
        if (acknowledgedAt != null) {
            return this;
        }
        return new IncidentResponseCycle(id, incidentId, cycleNumber, openedAt, at, mitigatedAt, resolvedAt);
    }

    public IncidentResponseCycle mitigate(Instant at) {
        if (mitigatedAt != null) {
            return this;
        }
        return new IncidentResponseCycle(id, incidentId, cycleNumber, openedAt, acknowledgedAt, at, resolvedAt);
    }

    public IncidentResponseCycle resolve(Instant at) {
        return new IncidentResponseCycle(id, incidentId, cycleNumber, openedAt, acknowledgedAt, mitigatedAt, at);
    }
}
