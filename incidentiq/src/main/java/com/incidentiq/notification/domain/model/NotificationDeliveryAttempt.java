package com.incidentiq.notification.domain.model;

import java.time.Instant;
import java.util.UUID;

public record NotificationDeliveryAttempt(
        UUID id,
        UUID deliveryId,
        int attemptNumber,
        String workerId,
        String outcome,
        String errorCode,
        String sanitizedError,
        long durationMs,
        Instant createdAt
) {
}
