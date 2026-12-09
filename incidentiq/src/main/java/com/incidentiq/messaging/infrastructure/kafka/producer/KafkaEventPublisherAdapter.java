package com.incidentiq.messaging.infrastructure.kafka.producer;

import com.incidentiq.messaging.application.port.out.EventPublisherPort;
import com.incidentiq.messaging.domain.exception.NonRetryableEventException;
import com.incidentiq.messaging.domain.exception.RetryableEventProcessingException;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.errors.InvalidTopicException;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.errors.SerializationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

/**
 * Synchronous-acknowledgment Kafka producer adapter enforcing topic allowlisting,
 * bounded send timeouts, and retryable vs non-retryable failure classification.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq.messaging", name = "enabled", havingValue = "true")
public class KafkaEventPublisherAdapter implements EventPublisherPort {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final MessagingProperties properties;
    private Tracer tracer;

    public KafkaEventPublisherAdapter(
            KafkaTemplate<String, String> kafkaTemplate,
            MessagingProperties properties
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    @Autowired(required = false)
    public void setTracer(Tracer tracer) {
        this.tracer = tracer;
    }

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
        Set<String> allowedTopics = Set.of(
                properties.getTopics().getLogsIngested(),
                properties.getTopics().getLogsDeadLetter(),
                properties.getTopics().getIncidentsDetected()
        );
        if (!allowedTopics.contains(topic)) {
            throw new NonRetryableEventException("DISALLOWED_TOPIC", "Topic is not in allowlist: " + topic);
        }

        ProducerRecord<String, String> record = new ProducerRecord<>(topic, partitionKey, payloadJson);
        record.headers().add("X-Event-Id", eventId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("X-Event-Type", eventType.getBytes(StandardCharsets.UTF_8));
        record.headers().add("X-Schema-Version", String.valueOf(schemaVersion).getBytes(StandardCharsets.UTF_8));
        record.headers().add("X-Replay-Count", String.valueOf(replayCount).getBytes(StandardCharsets.UTF_8));
        if (correlationId != null && !correlationId.isBlank()) {
            record.headers().add("X-Correlation-Id", correlationId.getBytes(StandardCharsets.UTF_8));
        }
        if (traceId != null && !traceId.isBlank()) {
            record.headers().add("X-Trace-Id", traceId.getBytes(StandardCharsets.UTF_8));
        }
        Span currentSpan = tracer != null ? tracer.currentSpan() : null;
        if (currentSpan != null) {
            TraceContext ctx = currentSpan.context();
            String traceFlags = Boolean.TRUE.equals(ctx.sampled()) ? "01" : "00";
            String traceParent = "00-" + ctx.traceId() + "-" + ctx.spanId() + "-" + traceFlags;
            record.headers().add("traceparent", traceParent.getBytes(StandardCharsets.UTF_8));
        }

        long timeoutMs = Math.max(500L, properties.getProducer().getSendTimeout().toMillis());
        try {
            SendResult<String, String> result = kafkaTemplate.send(record).get(timeoutMs, TimeUnit.MILLISECONDS);
            RecordMetadata metadata = result.getRecordMetadata();
            return new PublishResult(
                    metadata.partition(),
                    metadata.offset(),
                    Instant.ofEpochMilli(metadata.timestamp())
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RetryableEventProcessingException("Interrupted waiting for Kafka broker acknowledgment", ex);
        } catch (TimeoutException ex) {
            throw new RetryableEventProcessingException(
                    "Timed out awaiting Kafka broker ack after " + timeoutMs + " ms (uncertain delivery)", ex
            );
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            if (cause instanceof RecordTooLargeException
                    || cause instanceof SerializationException
                    || cause instanceof InvalidTopicException) {
                throw new NonRetryableEventException("KAFKA_REJECTED_RECORD", cause.getMessage(), cause);
            }
            throw new RetryableEventProcessingException("Kafka broker publish failed: " + cause.getMessage(), cause);
        }
    }
}
