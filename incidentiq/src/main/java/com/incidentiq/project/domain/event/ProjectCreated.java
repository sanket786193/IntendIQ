package com.incidentiq.project.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ProjectCreated(UUID eventId, UUID projectId, String slug, UUID createdBy, Instant occurredAt) {
}
