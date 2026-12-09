package com.incidentiq.incident.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Restricted descriptive update DTO. Status mutation is intentionally disallowed on PATCH;
 * callers must invoke dedicated lifecycle transition endpoints.
 */
public record UpdateIncidentDetailsRequest(
        @Size(min = 1, max = 255) String title,
        @Size(max = 10000) String description,
        @Size(max = 10000) String investigationSummary,
        @Size(max = 10000) String suspectedCause,
        Long expectedVersion,
        String status
) {
}
