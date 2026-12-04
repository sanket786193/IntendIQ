package com.incidentiq.audit.application.port.out;

import com.incidentiq.audit.domain.model.AuthAuditRecord;

/**
 * Outbound persistence contract for security audit records.
 */
public interface AuthAuditRepositoryPort {

    void save(AuthAuditRecord record);
}
