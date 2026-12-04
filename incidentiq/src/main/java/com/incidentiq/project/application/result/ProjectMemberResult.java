package com.incidentiq.project.application.result;

import com.incidentiq.project.domain.model.ProjectRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Minimal member representation without password hashes or sensitive tokens.
 */
public record ProjectMemberResult(
        UUID userId,
        String firstName,
        String lastName,
        String email,
        ProjectRole role,
        Instant joinedAt,
        Instant updatedAt
) {
}
