package com.incidentiq.audit.infrastructure.persistence;

import com.incidentiq.audit.application.port.out.ResourceAuditRepositoryPort;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.audit.infrastructure.persistence.mapper.ResourceAuditLogMapper;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataResourceAuditLogRepository;
import com.incidentiq.common.response.PagedResponse;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistence adapter for project/service audit logs.
 * Uses {@link Propagation#REQUIRES_NEW} for DENIED audit records so security denials survive
 * transaction rollbacks, while SUCCESS records join the caller's ACID transaction.
 */
@Component
public class ResourceAuditLogPersistenceAdapter implements ResourceAuditRepositoryPort {

    private final SpringDataResourceAuditLogRepository repository;
    private final ResourceAuditLogMapper mapper;

    public ResourceAuditLogPersistenceAdapter(
            SpringDataResourceAuditLogRepository repository,
            ResourceAuditLogMapper mapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public void save(ResourceAuditRecord record) {
        if (record.outcome() == AuditOutcome.DENIED || record.outcome() == AuditOutcome.FAILURE) {
            saveInNewTransaction(record);
            return;
        }
        repository.save(mapper.toEntity(record));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void saveInNewTransaction(ResourceAuditRecord record) {
        repository.save(mapper.toEntity(record));
    }

    @Override
    public PagedResponse<ResourceAuditRecord> findByProjectId(UUID projectId, int page, int size) {
        Page<ResourceAuditRecord> mapped = repository
                .findByProjectId(projectId, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(mapper::toDomain);
        return PagedResponse.from(mapped);
    }
}
