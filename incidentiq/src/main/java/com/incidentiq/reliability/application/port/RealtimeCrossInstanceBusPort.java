package com.incidentiq.reliability.application.port;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Ephemeral cross-instance pub/sub bus for multi-instance SSE fan-out.
 * Delivery is best-effort for active SSE connections; PostgreSQL notifications remain authoritative.
 */
public interface RealtimeCrossInstanceBusPort {

    record RealtimeFanOutMessage(UUID projectId, String eventType, String payloadJson, String sourceInstanceId) {
    }

    void publish(RealtimeFanOutMessage message);

    AutoCloseable subscribe(Consumer<RealtimeFanOutMessage> listener);
}
