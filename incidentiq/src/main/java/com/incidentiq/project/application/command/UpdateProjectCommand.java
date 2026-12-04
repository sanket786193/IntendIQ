package com.incidentiq.project.application.command;

import java.util.UUID;

public record UpdateProjectCommand(
        UUID projectId,
        UUID actingUserId,
        String name,
        String description
) {
}
