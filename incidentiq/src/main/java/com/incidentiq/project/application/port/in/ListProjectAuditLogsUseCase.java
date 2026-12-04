package com.incidentiq.project.application.port.in;

import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.common.response.PagedResponse;
import java.util.UUID;

public interface ListProjectAuditLogsUseCase {

    PagedResponse<ResourceAuditRecord> listAuditLogs(UUID projectId, UUID actingUserId, int page, int size);
}
