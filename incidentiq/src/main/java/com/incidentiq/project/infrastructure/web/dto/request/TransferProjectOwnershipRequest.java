package com.incidentiq.project.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TransferProjectOwnershipRequest(
        @NotNull(message = "newOwnerUserId is required")
        UUID newOwnerUserId
) {
}
