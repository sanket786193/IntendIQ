package com.incidentiq.audit.application.port.out;

import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.common.response.PagedResponse;
import java.util.UUID;

public interface ResourceAuditRepositoryPort {

    void save(ResourceAuditRecord record);

    PagedResponse<ResourceAuditRecord> findByProjectId(UUID projectId, int page, int size);
}
