package com.incidentiq.project.application.query;

import com.incidentiq.project.domain.model.ProjectStatus;
import java.util.UUID;

public record ListProjectsQuery(
        UUID actingUserId,
        ProjectStatus status,
        String search,
        int page,
        int size,
        String sortBy,
        String sortDirection
) {
}
