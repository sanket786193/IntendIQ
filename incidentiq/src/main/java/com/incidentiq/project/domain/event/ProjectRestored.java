package com.incidentiq.project.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ProjectRestored(UUID eventId, UUID projectId, UUID restoredBy, Instant occurredAt) {
}
