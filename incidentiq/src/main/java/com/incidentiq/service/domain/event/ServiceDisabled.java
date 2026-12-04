package com.incidentiq.service.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ServiceDisabled(UUID eventId, UUID projectId, UUID serviceId, UUID actorUserId, Instant occurredAt) {
}
