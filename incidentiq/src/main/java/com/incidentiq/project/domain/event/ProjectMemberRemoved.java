package com.incidentiq.project.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ProjectMemberRemoved(UUID eventId, UUID projectId, UUID userId, UUID removedBy, Instant occurredAt) {
}
