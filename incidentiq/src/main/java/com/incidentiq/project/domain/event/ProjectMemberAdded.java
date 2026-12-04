package com.incidentiq.project.domain.event;

import com.incidentiq.project.domain.model.ProjectRole;
import java.time.Instant;
import java.util.UUID;

public record ProjectMemberAdded(UUID eventId, UUID projectId, UUID userId, ProjectRole role, UUID assignedBy, Instant occurredAt) {
}
