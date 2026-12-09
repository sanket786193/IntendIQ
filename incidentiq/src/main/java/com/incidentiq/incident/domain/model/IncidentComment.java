package com.incidentiq.incident.domain.model;

import java.time.Instant;
import java.util.UUID;

public record IncidentComment(
        UUID id,
        UUID incidentId,
        UUID authorId,
        IncidentCommentType commentType,
        String content,
        boolean edited,
        Instant createdAt,
        Instant updatedAt,
        Instant deletedAt,
        long version
) {
    public boolean isDeleted() {
        return deletedAt != null;
    }
}
