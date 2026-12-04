package com.incidentiq.project.application.command;

import com.incidentiq.project.domain.model.ProjectRole;
import java.util.UUID;

public record UpdateProjectMemberRoleCommand(
        UUID projectId,
        UUID actingUserId,
        UUID targetUserId,
        ProjectRole role
) {
}
