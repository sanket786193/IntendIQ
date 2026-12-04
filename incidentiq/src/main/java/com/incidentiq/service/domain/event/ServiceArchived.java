package com.incidentiq.service.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ServiceArchived(UUID eventId, UUID projectId, UUID serviceId, UUID actorUserId, Instant occurredAt) {
}
