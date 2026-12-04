package com.incidentiq.project.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ProjectArchived(UUID eventId, UUID projectId, UUID archivedBy, Instant occurredAt) {
}
