package com.incidentiq.audit.application.usecase;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.application.port.out.AuthAuditRepositoryPort;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.audit.domain.model.AuthAuditRecord;
import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

/**
 * Application use case for recording sanitized security audit entries.
 * Preserves audit recording even when outer authentication flows fail or roll back.
 */
@Service
public class RecordAuthAuditService implements RecordAuthAuditUseCase {

    private static final Logger log = LoggerFactory.getLogger(RecordAuthAuditService.class);
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "currentpassword", "newpassword", "passwordhash",
            "token", "accesstoken", "refreshtoken", "secret", "authorization"
    );

    private final AuthAuditRepositoryPort auditRepository;
    private final Clock clock;

    public RecordAuthAuditService(AuthAuditRepositoryPort auditRepository, Clock clock) {
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    @Override
    public void record(
            UUID userId,
            AuthAuditEventType eventType,
            AuditOutcome outcome,
            String correlationId,
            Map<String, Object> metadata
    ) {
        String effectiveCorrelationId = (correlationId != null && !correlationId.isBlank())
                ? correlationId
                : MDC.get("correlationId");

        AuthAuditRecord record = new AuthAuditRecord(
                UUID.randomUUID(),
                userId,
                eventType,
                outcome,
                effectiveCorrelationId,
                sanitize(metadata),
                Instant.now(clock)
        );
        try {
            auditRepository.save(record);
        } catch (RuntimeException ex) {
            log.error("Failed to persist security audit record eventType={} outcome={}",
                    eventType, outcome, ex);
        }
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
