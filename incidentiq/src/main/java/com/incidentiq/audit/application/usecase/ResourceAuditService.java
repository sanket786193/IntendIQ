package com.incidentiq.audit.application.usecase;

import com.incidentiq.audit.application.port.in.QueryProjectAuditUseCase;
import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.application.port.out.ResourceAuditRepositoryPort;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.common.response.PagedResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records and queries sanitized project/service audit trail entries.
 */
@Service
public class ResourceAuditService implements RecordResourceAuditUseCase, QueryProjectAuditUseCase {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwordhash", "token", "accesstoken", "refreshtoken",
            "apikey", "secret", "secrethash", "authorization"
    );

    private final ResourceAuditRepositoryPort repository;
    private final Clock clock;

    public ResourceAuditService(ResourceAuditRepositoryPort repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(
            UUID actingUserId,
            UUID projectId,
            UUID serviceId,
            ResourceAuditAction action,
            String resourceType,
            UUID resourceId,
            AuditOutcome outcome,
            Map<String, Object> metadata
    ) {
        ResourceAuditRecord record = new ResourceAuditRecord(
                UUID.randomUUID(),
                actingUserId,
                projectId,
                serviceId,
                action,
                resourceType,
                resourceId,
                outcome,
                MDC.get("correlationId"),
                sanitize(metadata),
                Instant.now(clock)
        );
        repository.save(record);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ResourceAuditRecord> listProjectAuditLogs(UUID projectId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        return repository.findByProjectId(projectId, safePage, safeSize);
    }

    private Map<String, Object> sanitize(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Object> sanitized = new LinkedHashMap<>();
        metadata.forEach((key, value) -> {
            if (key != null && !SENSITIVE_KEYS.contains(key.toLowerCase())) {
                sanitized.put(key, value);
            }
        });
        return Collections.unmodifiableMap(sanitized);
    }
}
