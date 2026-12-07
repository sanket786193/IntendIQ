package com.incidentiq.rag.infrastructure.kafka.consumer;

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
import com.incidentiq.rag.application.port.in.IndexHistoricalIncidentUseCase;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import java.time.Clock;
import java.time.Instant;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes incident lifecycle events ({@code INCIDENT_RESOLVED}, {@code INCIDENT_REOPENED},
 * {@code INCIDENT_MERGED}) using durable consumer receipt idempotency to schedule historical
 * knowledge indexing or mark knowledge stale cleanly.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "rag.enabled"}, havingValue = "true")
public class KafkaHistoricalIncidentConsumer {

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort messagingConfig;
    private final RagConfigPort ragConfig;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final IndexHistoricalIncidentUseCase indexHistoricalUseCase;
    private final Clock clock;

    public KafkaHistoricalIncidentConsumer(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort messagingConfig,
            RagConfigPort ragConfig,
            ConsumerReceiptRepositoryPort receiptRepository,
            IndexHistoricalIncidentUseCase indexHistoricalUseCase,
            Clock clock
    ) {
        this.codec = codec;
        this.validator = validator;
        this.messagingConfig = messagingConfig;
        this.ragConfig = ragConfig;
        this.receiptRepository = receiptRepository;
        this.indexHistoricalUseCase = indexHistoricalUseCase;
        this.clock = clock;
    }

    @KafkaListener(
            id = "incidentiq-rag-historical-incident-listener",
            topics = "${incidentiq.messaging.topics.incidents-updated}",
            groupId = "${incidentiq.rag.consumer.historical-group-id}",
            containerFactory = "ragKafkaListenerContainerFactory"
    )
    @Transactional
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        validator.validateRawSize(record.value(), messagingConfig.maxEventBytes());
        ParsedEnvelopeHeader header = codec.peekHeader(record.value());
        if (header.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedEventSchemaException(header.eventType(), header.schemaVersion());
        }

        EventType type = EventType.fromString(header.eventType());
        if (type != EventType.INCIDENT_RESOLVED
                && type != EventType.INCIDENT_REOPENED
                && type != EventType.INCIDENT_MERGED) {
            acknowledgment.acknowledge();
            return;
        }

        EventEnvelope<IncidentLifecyclePayload> envelope = codec.deserializeIncidentLifecycle(record.value());
        validator.validateEnvelope(envelope);

        boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                ragConfig.historicalConsumerGroupId(),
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
        switch (type) {
            case INCIDENT_RESOLVED -> indexHistoricalUseCase.onIncidentResolved(
                    envelope.eventId(), envelope.projectId(), p.incidentId(),
                    p.version(), envelope.correlationId(), envelope.occurredAt()
            );
            case INCIDENT_REOPENED -> indexHistoricalUseCase.onIncidentReopened(
                    envelope.eventId(), envelope.projectId(), p.incidentId(),
                    p.version(), p.reason(), envelope.occurredAt()
            );
            case INCIDENT_MERGED -> indexHistoricalUseCase.onIncidentMerged(
                    envelope.eventId(), envelope.projectId(), p.incidentId(),
                    p.targetIncidentId(), p.version(), envelope.occurredAt()
            );
            default -> {}
        }
        acknowledgment.acknowledge();
    }
}
