package com.incidentiq.project.infrastructure.web.dto.response;

import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ProjectAuditLogResponse(
        UUID id,
        UUID actingUserId,
        UUID projectId,
        UUID serviceId,
        ResourceAuditAction action,
        String resourceType,
        UUID resourceId,
        AuditOutcome outcome,
        String correlationId,
        Map<String, Object> metadata,
        Instant createdAt
) {
    public static ProjectAuditLogResponse from(ResourceAuditRecord record) {
        return new ProjectAuditLogResponse(
                record.id(),
                record.actingUserId(),
                record.projectId(),
                record.serviceId(),
                record.action(),
                record.resourceType(),
                record.resourceId(),
                record.outcome(),
                record.correlationId(),
                record.metadata(),
                record.createdAt()
        );
    }
}
