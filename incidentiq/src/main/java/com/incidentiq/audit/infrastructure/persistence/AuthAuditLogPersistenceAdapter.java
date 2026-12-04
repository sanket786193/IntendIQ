package com.incidentiq.audit.infrastructure.persistence;

import com.incidentiq.audit.application.port.out.AuthAuditRepositoryPort;
import com.incidentiq.audit.domain.model.AuthAuditRecord;
import com.incidentiq.audit.infrastructure.persistence.mapper.AuthAuditLogMapper;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataAuthAuditLogRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistence adapter for security audit logs.
 * Uses {@link Propagation#REQUIRES_NEW} so audit entries for failed login or token-reuse
 * attempts survive outer transaction rollbacks.
 */
@Component
public class AuthAuditLogPersistenceAdapter implements AuthAuditRepositoryPort {

    private final SpringDataAuthAuditLogRepository repository;
    private final AuthAuditLogMapper mapper;

    public AuthAuditLogPersistenceAdapter(
            SpringDataAuthAuditLogRepository repository,
            AuthAuditLogMapper mapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(AuthAuditRecord record) {
        repository.save(mapper.toEntity(record));
    }
}
