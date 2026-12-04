package com.incidentiq.audit.application.port.in;

import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.common.response.PagedResponse;
import java.util.UUID;

/**
 * Public inbound port for querying paginated audit logs scoped to a project.
 */
public interface QueryProjectAuditUseCase {

    PagedResponse<ResourceAuditRecord> listProjectAuditLogs(UUID projectId, int page, int size);
}
