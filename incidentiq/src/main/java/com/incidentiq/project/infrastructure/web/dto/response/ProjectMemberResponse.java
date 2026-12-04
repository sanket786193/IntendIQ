package com.incidentiq.project.infrastructure.web.dto.response;

import com.incidentiq.project.application.result.ProjectMemberResult;
import com.incidentiq.project.domain.model.ProjectRole;
import java.time.Instant;
import java.util.UUID;

public record ProjectMemberResponse(
        UUID userId,
        String firstName,
        String lastName,
        String email,
        ProjectRole role,
        Instant joinedAt,
        Instant updatedAt
) {
    public static ProjectMemberResponse from(ProjectMemberResult result) {
        return new ProjectMemberResponse(
                result.userId(),
                result.firstName(),
                result.lastName(),
                result.email(),
                result.role(),
                result.joinedAt(),
                result.updatedAt()
        );
    }
}
