package com.incidentiq.detection.infrastructure.kafka.consumer;

import com.incidentiq.detection.application.port.in.ProcessDetectedLogEventUseCase;
import com.incidentiq.detection.application.port.out.DetectionMetricsPort;
import com.incidentiq.detection.domain.model.DetectionEventInput;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort.ParsedEnvelopeHeader;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import com.incidentiq.messaging.domain.model.EventType;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Dedicated detection consumer listening in group {@code incidentiq-incident-detection-v1}.
 * Validates envelopes explicitly and commits offsets only after transactional evaluation commits.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "detection.enabled"}, havingValue = "true")
public class KafkaDetectionLogConsumer {

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort messagingConfig;
    private final ProcessDetectedLogEventUseCase processUseCase;
    private final DetectionMetricsPort metrics;

    public KafkaDetectionLogConsumer(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort messagingConfig,
            ProcessDetectedLogEventUseCase processUseCase,
            DetectionMetricsPort metrics
    ) {
        this.codec = codec;
        this.validator = validator;
        this.messagingConfig = messagingConfig;
        this.processUseCase = processUseCase;
        this.metrics = metrics;
    }

    @KafkaListener(
            id = "incidentiq-detection-logs-listener",
            topics = "${incidentiq.messaging.topics.logs-ingested}",
            groupId = "${incidentiq.detection.consumer.group-id}",
            containerFactory = "detectionKafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        try {
            validator.validateRawSize(record.value(), messagingConfig.maxEventBytes());
            ParsedEnvelopeHeader header = codec.peekHeader(record.value());
            if (!EventType.LOG_INGESTED.name().equals(header.eventType())
                    || header.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
                throw new UnsupportedEventSchemaException(header.eventType(), header.schemaVersion());
            }

            EventEnvelope<LogIngestedPayload> envelope = codec.deserializeLogIngested(record.value());
            validator.validateEnvelope(envelope);
            LogIngestedPayload p = envelope.payload();

            DetectionEventInput input = new DetectionEventInput(
                    envelope.eventId(),
                    p.logId(),
                    p.sourceEventId(),
                    envelope.projectId(),
                    envelope.serviceId(),
                    envelope.environment(),
                    p.level(),
                    p.message(),
                    p.exceptionType(),
                    p.loggerName(),
                    p.topStackFrame(),
                    p.eventCategory(),
                    p.requestId(),
                    p.httpStatus(),
                    p.durationMs(),
                    envelope.traceId(),
                    envelope.correlationId(),
                    p.occurredAt()
            );

            processUseCase.process(input, record.topic(), record.partition(), record.offset());
            acknowledgment.acknowledge();
        } catch (RuntimeException ex) {
            metrics.recordEventRejected();
            throw ex;
        }
    }
}
