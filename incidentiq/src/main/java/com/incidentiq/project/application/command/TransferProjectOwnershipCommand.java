package com.incidentiq.project.application.command;

import java.util.UUID;

public record TransferProjectOwnershipCommand(
        UUID projectId,
        UUID actingUserId,
        UUID newOwnerUserId
) {
}
