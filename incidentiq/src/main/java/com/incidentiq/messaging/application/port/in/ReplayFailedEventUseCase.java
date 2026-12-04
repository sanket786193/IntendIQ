package com.incidentiq.messaging.application.port.in;

import java.util.UUID;

/**
 * Controlled operational replay contract for scheduling failed outbox events
 * back for publication without altering their original domain event identity.
 */
public interface ReplayFailedEventUseCase {

    ReplayResult replayFailedOutboxEvent(UUID outboxEventId, UUID actingAdminUserId, String reason);

    record ReplayResult(
            UUID outboxEventId,
            UUID eventId,
            String topic,
            String status,
            boolean skippedAlreadyProcessed,
            int replayCount
    ) {
    }
}
