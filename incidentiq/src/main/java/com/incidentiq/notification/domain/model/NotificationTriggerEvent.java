package com.incidentiq.notification.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record NotificationTriggerEvent(
        UUID sourceEventId,
        String eventType,
        UUID projectId,
        UUID serviceId,
        String environment,
        String resourceType,
        UUID resourceId,
        UUID incidentId,
        String incidentReference,
        NotificationSeverity severity,
        UUID assignedToUserId,
        UUID previousAssignedToUserId,
        String title,
        String summary,
        String actionUrl,
        String correlationId,
        Instant occurredAt,
        Map<String, Object> attributes
) {
}
