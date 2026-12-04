package com.incidentiq.audit.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable domain record for project and service audit history.
 * Metadata must never contain passwords, JWTs, plaintext API keys, or credential hashes.
 */
public record ResourceAuditRecord(
        UUID id,
        UUID actingUserId,
        UUID projectId,
        UUID serviceId,
        ResourceAuditAction action,
        String resourceType,
        UUID resourceId,
        AuditOutcome outcome,
        String correlationId,
        Map<String, Object> metadata,
        Instant createdAt
) {
}
