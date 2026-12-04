package com.incidentiq.project.infrastructure.web.dto.request;

import com.incidentiq.project.domain.model.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record UpdateProjectMemberRoleRequest(
        @NotNull(message = "Project role is required")
        ProjectRole role
) {
}
