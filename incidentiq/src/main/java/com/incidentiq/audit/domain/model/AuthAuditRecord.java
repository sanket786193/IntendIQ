package com.incidentiq.audit.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable domain representation of an authentication/security audit entry.
 * Metadata must contain only sanitized non-credential operational context.
 */
public record AuthAuditRecord(
        UUID id,
        UUID userId,
        AuthAuditEventType eventType,
        AuditOutcome outcome,
        String correlationId,
        Map<String, Object> metadata,
        Instant createdAt
) {
}
