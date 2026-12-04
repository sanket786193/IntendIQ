package com.incidentiq.project.application.command;

import com.incidentiq.project.domain.model.ProjectRole;
import java.util.UUID;

public record AddProjectMemberCommand(
        UUID projectId,
        UUID actingUserId,
        String email,
        ProjectRole role
) {
}
