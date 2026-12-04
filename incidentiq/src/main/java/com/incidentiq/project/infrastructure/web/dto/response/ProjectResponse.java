package com.incidentiq.project.infrastructure.web.dto.response;

import com.incidentiq.project.application.result.ProjectResult;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.time.Instant;
import java.util.UUID;

public record ProjectResponse(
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
    public static ProjectResponse from(ProjectResult result) {
        return new ProjectResponse(
                result.id(),
                result.name(),
                result.slug(),
                result.description(),
                result.status(),
                result.currentUserRole(),
                result.createdAt(),
                result.updatedAt(),
                result.archivedAt()
        );
    }
}
