package com.incidentiq.project.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ProjectUpdated(UUID eventId, UUID projectId, UUID updatedBy, Instant occurredAt) {
}
