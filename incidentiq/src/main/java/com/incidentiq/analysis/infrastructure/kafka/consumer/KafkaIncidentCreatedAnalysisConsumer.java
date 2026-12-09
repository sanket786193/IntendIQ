package com.incidentiq.analysis.infrastructure.kafka.consumer;

import com.incidentiq.analysis.application.command.ScheduleAutomaticInvestigationCommand;
import com.incidentiq.analysis.application.port.in.RequestInvestigationUseCase;
import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort.ParsedEnvelopeHeader;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentLifecyclePayload;
import com.incidentiq.messaging.domain.model.EventType;
import java.time.Clock;
import java.time.Instant;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes {@code INCIDENT_CREATED} events to schedule durable AI investigation jobs
 * atomically without blocking on LLM provider execution.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "ai.enabled"}, havingValue = "true")
public class KafkaIncidentCreatedAnalysisConsumer {

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort messagingConfig;
    private final AnalysisConfigPort analysisConfig;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final RequestInvestigationUseCase requestUseCase;
    private final Clock clock;

    public KafkaIncidentCreatedAnalysisConsumer(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort messagingConfig,
            AnalysisConfigPort analysisConfig,
            ConsumerReceiptRepositoryPort receiptRepository,
            RequestInvestigationUseCase requestUseCase,
            Clock clock
    ) {
        this.codec = codec;
        this.validator = validator;
        this.messagingConfig = messagingConfig;
        this.analysisConfig = analysisConfig;
        this.receiptRepository = receiptRepository;
        this.requestUseCase = requestUseCase;
        this.clock = clock;
    }

    @KafkaListener(
            id = "incidentiq-ai-incident-created-listener",
            topics = "${incidentiq.messaging.topics.incidents-created}",
            groupId = "${incidentiq.ai.consumer.group-id}",
            containerFactory = "analysisKafkaListenerContainerFactory"
    )
    @Transactional
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        validator.validateRawSize(record.value(), messagingConfig.maxEventBytes());
        ParsedEnvelopeHeader header = codec.peekHeader(record.value());
        if (!EventType.INCIDENT_CREATED.name().equals(header.eventType())
                || header.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedEventSchemaException(header.eventType(), header.schemaVersion());
        }

        EventEnvelope<IncidentLifecyclePayload> envelope = codec.deserializeIncidentLifecycle(record.value());
        validator.validateEnvelope(envelope);

        boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                analysisConfig.consumerGroupId(),
                envelope.eventId(),
                record.topic(),
                record.partition(),
                record.offset(),
                Instant.now(clock)
        ));
        if (!claimed) {
            acknowledgment.acknowledge();
            return;
        }

        IncidentLifecyclePayload p = envelope.payload();
        requestUseCase.scheduleAutomatic(new ScheduleAutomaticInvestigationCommand(
                envelope.eventId(),
                p.incidentId(),
                envelope.projectId(),
                envelope.serviceId(),
                envelope.environment(),
                p.severity(),
                p.source(),
                p.version(),
                envelope.correlationId(),
                envelope.occurredAt()
        ));
        acknowledgment.acknowledge();
    }
}
