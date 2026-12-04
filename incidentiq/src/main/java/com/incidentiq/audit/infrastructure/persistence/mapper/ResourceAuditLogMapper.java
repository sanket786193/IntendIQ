package com.incidentiq.audit.infrastructure.persistence.mapper;

import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.audit.infrastructure.persistence.entity.ResourceAuditLogEntity;
import org.springframework.stereotype.Component;

@Component
public class ResourceAuditLogMapper {

    public ResourceAuditLogEntity toEntity(ResourceAuditRecord record) {
        return new ResourceAuditLogEntity(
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

    public ResourceAuditRecord toDomain(ResourceAuditLogEntity entity) {
        return new ResourceAuditRecord(
                entity.getId(),
                entity.getActingUserId(),
                entity.getProjectId(),
                entity.getServiceId(),
                entity.getAction(),
                entity.getResourceType(),
                entity.getResourceId(),
                entity.getOutcome(),
                entity.getCorrelationId(),
                entity.getMetadata(),
                entity.getCreatedAt()
        );
    }
}
