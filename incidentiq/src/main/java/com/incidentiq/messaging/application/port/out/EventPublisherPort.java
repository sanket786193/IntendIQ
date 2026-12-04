package com.incidentiq.messaging.application.port.out;

import java.time.Instant;
import java.util.UUID;

public interface EventPublisherPort {

    PublishResult publish(
            String topic,
            String partitionKey,
            UUID eventId,
            String eventType,
            int schemaVersion,
            String correlationId,
            String traceId,
            int replayCount,
            String payloadJson
    );

    record PublishResult(int partition, long offset, Instant timestamp) {
    }
}
