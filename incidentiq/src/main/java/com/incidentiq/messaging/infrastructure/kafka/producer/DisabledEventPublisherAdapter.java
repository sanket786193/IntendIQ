package com.incidentiq.messaging.infrastructure.kafka.producer;

import com.incidentiq.messaging.application.port.out.EventPublisherPort;
import com.incidentiq.messaging.domain.exception.RetryableEventProcessingException;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Fallback publisher when {@code incidentiq.messaging.enabled=false}.
 * Ensures outbox events remain durable in PostgreSQL rather than silently discarded.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq.messaging", name = "enabled", havingValue = "false", matchIfMissing = false)
public class DisabledEventPublisherAdapter implements EventPublisherPort {

    @Override
    public PublishResult publish(
            String topic,
            String partitionKey,
            UUID eventId,
            String eventType,
            int schemaVersion,
            String correlationId,
            String traceId,
            int replayCount,
            String payloadJson
    ) {
        throw new RetryableEventProcessingException("Messaging is disabled; outbox event remains queued");
    }
}
