package com.incidentiq.notification.application.port.out;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public interface RealtimeStreamPort {

    void publishProjectEvent(UUID projectId, RealtimeStreamEvent event);

    record RealtimeStreamEvent(
            String eventId,
            String eventType,
            UUID projectId,
            UUID incidentId,
            String resourceType,
            UUID resourceId,
            String severity,
            String title,
            Instant occurredAt,
            Map<String, Object> data
    ) {
    }
}
