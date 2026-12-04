package com.incidentiq.project.infrastructure.web.dto.request;

import com.incidentiq.project.domain.model.ProjectRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AddProjectMemberRequest(
        @NotBlank(message = "Member email is required")
        @Email(message = "Email format is invalid")
        String email,

        @NotNull(message = "Project role is required")
        ProjectRole role
) {
}
