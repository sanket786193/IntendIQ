package com.incidentiq.incident.infrastructure.kafka.consumer;

import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase;
import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase.DetectedIncidentInput;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort.ParsedEnvelopeHeader;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentDetectedPayload;
import com.incidentiq.messaging.domain.model.EventType;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Dedicated incident-management consumer listening on {@code incidentiq.incidents.detected.v1}
 * in consumer group {@code incidentiq-incident-management-v1}.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "incident.enabled"}, havingValue = "true")
public class KafkaIncidentDetectedConsumer {

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort messagingConfig;
    private final ProcessDetectedIncidentUseCase processUseCase;

    public KafkaIncidentDetectedConsumer(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort messagingConfig,
            ProcessDetectedIncidentUseCase processUseCase
    ) {
        this.codec = codec;
        this.validator = validator;
        this.messagingConfig = messagingConfig;
        this.processUseCase = processUseCase;
    }

    @KafkaListener(
            id = "incidentiq-incident-management-listener",
            topics = "${incidentiq.messaging.topics.incidents-detected}",
            groupId = "${incidentiq.incident.consumer.group-id}",
            containerFactory = "incidentKafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        validator.validateRawSize(record.value(), messagingConfig.maxEventBytes());
        ParsedEnvelopeHeader header = codec.peekHeader(record.value());
        if (!EventType.INCIDENT_DETECTED.name().equals(header.eventType())
                || header.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedEventSchemaException(header.eventType(), header.schemaVersion());
        }

        EventEnvelope<IncidentDetectedPayload> envelope = codec.deserializeIncidentDetected(record.value());
        validator.validateEnvelope(envelope);
        IncidentDetectedPayload p = envelope.payload();

        DetectedIncidentInput input = new DetectedIncidentInput(
                envelope.eventId(),
                p.candidateId(),
                p.episodeId(),
                p.ruleId(),
                p.ruleRevision(),
                envelope.projectId(),
                envelope.serviceId(),
                envelope.environment(),
                p.fingerprint(),
                p.severity(),
                p.ruleType(),
                p.observedValue(),
                p.threshold(),
                p.windowSeconds(),
                p.evidenceLogIds(),
                envelope.correlationId(),
                envelope.traceId(),
                envelope.occurredAt()
        );

        processUseCase.process(input, record.topic(), record.partition(), record.offset());
        acknowledgment.acknowledge();
    }
}
