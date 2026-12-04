package com.incidentiq.project.infrastructure.persistence.repository;

import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.time.Instant;
import java.util.UUID;

public record ProjectWithRoleProjection(
        UUID id,
        String name,
        String slug,
        String description,
        ProjectStatus status,
        ProjectRole currentUserRole,
        Instant createdAt,
        Instant updatedAt,
        Instant archivedAt
) {
}
