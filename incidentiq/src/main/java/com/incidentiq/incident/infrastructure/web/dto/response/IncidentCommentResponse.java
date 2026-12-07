package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.domain.model.IncidentComment;
import java.time.Instant;
import java.util.UUID;

public record IncidentCommentResponse(
        UUID id,
        UUID incidentId,
        UUID authorId,
        String commentType,
        String content,
        boolean edited,
        Instant createdAt,
        Instant updatedAt,
        Instant deletedAt,
        long version
) {
    public static IncidentCommentResponse from(IncidentComment c) {
        return new IncidentCommentResponse(
                c.id(), c.incidentId(), c.authorId(), c.commentType().name(),
                c.content(), c.edited(), c.createdAt(), c.updatedAt(), c.deletedAt(), c.version()
        );
    }
}
