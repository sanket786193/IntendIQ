package com.incidentiq.service.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ServiceUpdated(UUID eventId, UUID projectId, UUID serviceId, UUID updatedBy, Instant occurredAt) {
}
