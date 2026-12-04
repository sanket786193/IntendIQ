package com.incidentiq.project.domain.event;

import com.incidentiq.project.domain.model.ProjectRole;
import java.time.Instant;
import java.util.UUID;

public record ProjectMemberRoleChanged(
        UUID eventId, UUID projectId, UUID userId, ProjectRole previousRole, ProjectRole newRole, UUID changedBy, Instant occurredAt
) {
}
