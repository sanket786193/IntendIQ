package com.incidentiq.project.application.command;

import java.util.UUID;

public record CreateProjectCommand(
        UUID actingUserId,
        String name,
        String description
) {
}
