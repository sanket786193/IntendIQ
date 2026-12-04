package com.incidentiq.messaging.application.handler;

import com.incidentiq.messaging.domain.model.EventEnvelope;
import java.time.Instant;

/**
 * Type-safe handler contract for processing validated domain event envelopes.
 */
public interface EventHandler<T> {

    boolean supports(String eventType, int schemaVersion);

    Class<T> payloadType();

    void handle(EventEnvelope<T> envelope, EventContext context);

    record EventContext(
            String consumerName,
            String topic,
            int partition,
            long offset,
            Instant receivedAt
    ) {
    }
}
