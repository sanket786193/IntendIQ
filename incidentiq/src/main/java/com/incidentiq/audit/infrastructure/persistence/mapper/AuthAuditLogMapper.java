package com.incidentiq.audit.infrastructure.persistence.mapper;

import com.incidentiq.audit.domain.model.AuthAuditRecord;
import com.incidentiq.audit.infrastructure.persistence.entity.AuthAuditLogEntity;
import org.springframework.stereotype.Component;

@Component
public class AuthAuditLogMapper {

    public AuthAuditLogEntity toEntity(AuthAuditRecord record) {
        return new AuthAuditLogEntity(
                record.id(),
                record.userId(),
                record.eventType(),
                record.outcome(),
                record.correlationId(),
                record.metadata(),
                record.createdAt()
        );
    }
}
