package com.incidentiq.audit.application.port.in;

import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import java.util.Map;
import java.util.UUID;

/**
 * Public inbound port exposed by the {@code audit} module so {@code auth} and {@code security}
 * can record security audit events without accessing audit persistence internals.
 */
public interface RecordAuthAuditUseCase {

    void record(
            UUID userId,
            AuthAuditEventType eventType,
            AuditOutcome outcome,
            String correlationId,
            Map<String, Object> metadata
    );
}
