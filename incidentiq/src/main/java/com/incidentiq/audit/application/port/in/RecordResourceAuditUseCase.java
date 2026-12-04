package com.incidentiq.audit.application.port.in;

import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import java.util.Map;
import java.util.UUID;

/**
 * Public inbound port for recording project, membership, service, and credential audit logs.
 */
public interface RecordResourceAuditUseCase {

    void record(
            UUID actingUserId,
            UUID projectId,
            UUID serviceId,
            ResourceAuditAction action,
            String resourceType,
            UUID resourceId,
            AuditOutcome outcome,
            Map<String, Object> metadata
    );
}
