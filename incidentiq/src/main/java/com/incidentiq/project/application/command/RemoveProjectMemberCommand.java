package com.incidentiq.project.application.command;

import java.util.UUID;

public record RemoveProjectMemberCommand(
        UUID projectId,
        UUID actingUserId,
        UUID targetUserId
) {
}
