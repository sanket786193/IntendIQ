package com.incidentiq.messaging.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ConsumerReceipt(
        String consumerName,
        UUID eventId,
        String topic,
        Integer partitionNumber,
        Long kafkaOffset,
        Instant processedAt
) {
    public ConsumerReceipt {
        if (consumerName == null || consumerName.isBlank()) {
            throw new IllegalArgumentException("consumerName must not be blank");
        }
        Objects.requireNonNull(eventId, "eventId must not be null");
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("topic must not be blank");
        }
        Objects.requireNonNull(processedAt, "processedAt must not be null");
    }
}
