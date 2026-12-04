package com.incidentiq.project.application.result;

import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.time.Instant;
import java.util.UUID;

public record ProjectResult(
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
    public static ProjectResult from(Project project, ProjectRole currentUserRole) {
        return new ProjectResult(
                project.getId().value(),
                project.getName(),
                project.getSlug(),
                project.getDescription(),
                project.getStatus(),
                currentUserRole,
                project.getCreatedAt(),
                project.getUpdatedAt(),
                project.getArchivedAt()
        );
    }
}
