package com.incidentiq.messaging.infrastructure.kafka.error;

import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.domain.exception.DeadLetterPublicationException;
import com.incidentiq.messaging.domain.exception.InvalidEventEnvelopeException;
import com.incidentiq.messaging.domain.exception.NonRetryableEventException;
import com.incidentiq.messaging.domain.service.ErrorMessageSanitizer;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import tools.jackson.databind.ObjectMapper;

/**
 * Controlled Dead Letter Topic recoverer that strips/omits unparseable or untrusted payloads,
 * attaches bounded failure diagnostic headers, awaits broker DLT acknowledgment, and fails loudly
 * without offset commit if DLT publication fails.
 */
public class KafkaDeadLetterRecoverer implements ConsumerRecordRecoverer {

    private static final Logger log = LoggerFactory.getLogger(KafkaDeadLetterRecoverer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final MessagingProperties properties;
    private final EventEnvelopeCodecPort codec;
    private final MessagingMetricsPort metrics;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public KafkaDeadLetterRecoverer(
            KafkaTemplate<String, String> kafkaTemplate,
            MessagingProperties properties,
            EventEnvelopeCodecPort codec,
            MessagingMetricsPort metrics,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
        this.codec = codec;
        this.metrics = metrics;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public void accept(ConsumerRecord<?, ?> record, Exception exception) {
        String dltTopic;
        if (properties.getTopics().getIncidentsDetected().equals(record.topic())) {
            dltTopic = properties.getTopics().getIncidentsDetectedDeadLetter();
        } else if (properties.getTopics().getAnalysisRequested().equals(record.topic())) {
            dltTopic = properties.getTopics().getAnalysisRequestedDeadLetter();
        } else if (properties.getTopics().getKnowledgeIndexingRequested().equals(record.topic())) {
            dltTopic = properties.getTopics().getKnowledgeIndexingRequestedDeadLetter();
        } else {
            dltTopic = properties.getTopics().getLogsDeadLetter();
        }
        TopicPartition targetPartition = new TopicPartition(dltTopic, Math.max(0, record.partition()));

        String rawValue = record.value() != null ? String.valueOf(record.value()) : null;
        String eventId = headerOrNull(record, "X-Event-Id");
        String eventType = headerOrNull(record, "X-Event-Type");
        String correlationId = headerOrNull(record, "X-Correlation-Id");

        boolean trustedSanitizedEnvelope = false;
        if (rawValue != null && rawValue.getBytes(StandardCharsets.UTF_8).length <= properties.getMaxEventBytes()) {
            try {
                var parsed = codec.peekHeader(rawValue);
                if (eventId == null && parsed.eventId() != null) {
                    eventId = parsed.eventId().toString();
                }
                if (eventType == null) {
                    eventType = parsed.eventType();
                }
                if (correlationId == null) {
                    correlationId = parsed.correlationId();
                }
                trustedSanitizedEnvelope = !(unwrap(exception) instanceof InvalidEventEnvelopeException);
            } catch (RuntimeException ignored) {
                trustedSanitizedEnvelope = false;
            }
        }

        Throwable root = unwrap(exception);
        String classification = (root instanceof NonRetryableEventException nre)
                ? nre.getClassification()
                : "RETRY_EXHAUSTED";
        int retryAttempts = (root instanceof NonRetryableEventException)
                ? 0
                : properties.getConsumer().getMaxRetries();
        String sanitizedError = ErrorMessageSanitizer.sanitize(root);
        Instant failedAt = Instant.now(clock);

        Map<String, Object> dltBody = new LinkedHashMap<>();
        dltBody.put("originalTopic", record.topic());
        dltBody.put("originalPartition", record.partition());
        dltBody.put("originalOffset", record.offset());
        dltBody.put("originalEventId", eventId);
        dltBody.put("eventType", eventType);
        dltBody.put("failureClassification", classification);
        dltBody.put("retryAttempts", retryAttempts);
        dltBody.put("failedAt", failedAt.toString());
        dltBody.put("correlationId", correlationId);
        dltBody.put("sanitizedError", sanitizedError);
        dltBody.put("payloadRetained", trustedSanitizedEnvelope);
        dltBody.put("originalPayload", trustedSanitizedEnvelope ? rawValue : "[UNTRUSTED_OR_INVALID_PAYLOAD_OMITTED]");

        String serializedBody;
        try {
            serializedBody = objectMapper.writeValueAsString(dltBody);
        } catch (Exception jsonEx) {
            throw new DeadLetterPublicationException("Failed to serialize DLT envelope", jsonEx);
        }

        String key = record.key() != null ? String.valueOf(record.key()) : "unknown";
        ProducerRecord<String, String> dltRecord = new ProducerRecord<>(
                targetPartition.topic(), targetPartition.partition(), key, serializedBody
        );
        dltRecord.headers().add("X-Original-Topic", record.topic().getBytes(StandardCharsets.UTF_8));
        dltRecord.headers().add("X-Original-Partition", String.valueOf(record.partition()).getBytes(StandardCharsets.UTF_8));
        dltRecord.headers().add("X-Original-Offset", String.valueOf(record.offset()).getBytes(StandardCharsets.UTF_8));
        dltRecord.headers().add("X-Failure-Classification", classification.getBytes(StandardCharsets.UTF_8));
        dltRecord.headers().add("X-Retry-Attempts", String.valueOf(retryAttempts).getBytes(StandardCharsets.UTF_8));
        dltRecord.headers().add("X-Failure-Timestamp", failedAt.toString().getBytes(StandardCharsets.UTF_8));
        if (eventId != null) {
            dltRecord.headers().add("X-Original-Event-Id", eventId.getBytes(StandardCharsets.UTF_8));
        }
        if (eventType != null) {
            dltRecord.headers().add("X-Event-Type", eventType.getBytes(StandardCharsets.UTF_8));
        }
        if (correlationId != null) {
            dltRecord.headers().add("X-Correlation-Id", correlationId.getBytes(StandardCharsets.UTF_8));
        }

        long timeoutMs = Math.max(500L, properties.getProducer().getSendTimeout().toMillis());
        try {
            kafkaTemplate.send(dltRecord).get(timeoutMs, TimeUnit.MILLISECONDS);
            metrics.recordConsumerDeadLetter();
            log.error(
                    "Routed failed event to DLT={} originalTopic={} partition={} offset={} eventId={} classification={}",
                    dltTopic, record.topic(), record.partition(), record.offset(), eventId, classification
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new DeadLetterPublicationException("Interrupted while publishing to Dead Letter Topic", ex);
        } catch (Exception ex) {
            log.error(
                    "CRITICAL: Dead Letter Topic publication failed for topic={} partition={} offset={}",
                    record.topic(), record.partition(), record.offset(), ex
            );
            throw new DeadLetterPublicationException("Dead Letter Topic publication failed", ex);
        }
    }

    private Throwable unwrap(Throwable ex) {
        Throwable current = ex;
        while (current.getCause() != null && current.getCause() != current) {
            if (current instanceof NonRetryableEventException) {
                return current;
            }
            current = current.getCause();
        }
        return current;
    }

    private String headerOrNull(ConsumerRecord<?, ?> record, String name) {
        var h = record.headers().lastHeader(name);
        if (h == null || h.value() == null) {
            return null;
        }
        return new String(h.value(), StandardCharsets.UTF_8);
    }
}
