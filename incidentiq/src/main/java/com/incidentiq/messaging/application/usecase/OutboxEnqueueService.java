package com.incidentiq.messaging.application.usecase;

import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentDetectedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import com.incidentiq.messaging.domain.model.EventId;
import com.incidentiq.messaging.domain.model.EventType;
import com.incidentiq.messaging.domain.model.OutboxEvent;
import com.incidentiq.messaging.domain.model.OutboxStatus;
import com.incidentiq.messaging.domain.service.PartitionKeyGenerator;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Atomically constructs and enqueues immutable outbox events inside the caller's
 * PostgreSQL transaction ({@code Propagation.MANDATORY}). Never publishes directly to Kafka.
 */
@Service
public class OutboxEnqueueService implements EnqueueOutboxEventUseCase {

    private static final String INGESTION_SOURCE = "incidentiq.ingestion";
    private static final String DETECTION_SOURCE = "incidentiq.detection";
    private static final String LOG_AGGREGATE_TYPE = "LOG_EVENT";
    private static final String EPISODE_AGGREGATE_TYPE = "DETECTION_EPISODE";

    private final OutboxRepositoryPort outboxRepository;
    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort config;
    private final Clock clock;

    public OutboxEnqueueService(
            OutboxRepositoryPort outboxRepository,
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort config,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.codec = codec;
        this.validator = validator;
        this.config = config;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueLogIngestedBatch(List<EnqueueLogIngestedCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            return;
        }
        Instant now = Instant.now(clock);
        String topic = config.logsIngestedTopic();
        int maxBytes = config.maxEventBytes();

        List<OutboxEvent> outboxEvents = new ArrayList<>(commands.size());
        for (EnqueueLogIngestedCommand cmd : commands) {
            EventId domainEventId = EventId.random();
            LogIngestedPayload payload = new LogIngestedPayload(
                    cmd.logId(),
                    cmd.sourceEventId(),
                    cmd.level(),
                    cmd.message(),
                    cmd.exceptionType(),
                    cmd.loggerName(),
                    cmd.topStackFrame(),
                    cmd.eventCategory(),
                    cmd.requestId(),
                    cmd.httpStatus(),
                    cmd.durationMs(),
                    cmd.occurredAt()
            );
            EventEnvelope<LogIngestedPayload> envelope = new EventEnvelope<>(
                    domainEventId.value(),
                    EventType.LOG_INGESTED.name(),
                    EventEnvelope.CURRENT_SCHEMA_VERSION,
                    INGESTION_SOURCE,
                    LOG_AGGREGATE_TYPE,
                    cmd.logId(),
                    cmd.projectId(),
                    cmd.serviceId(),
                    cmd.environment(),
                    cmd.occurredAt(),
                    null,
                    cmd.correlationId(),
                    null,
                    cmd.traceId(),
                    payload
            );
            validator.validateEnvelope(envelope);
            String payloadJson = codec.serialize(envelope);
            validator.validateRawSize(payloadJson, maxBytes);

            String partitionKey = PartitionKeyGenerator.forService(cmd.projectId(), cmd.serviceId());
            outboxEvents.add(new OutboxEvent(
                    domainEventId.value(),
                    EventType.LOG_INGESTED.name(),
                    EventEnvelope.CURRENT_SCHEMA_VERSION,
                    LOG_AGGREGATE_TYPE,
                    cmd.logId(),
                    cmd.projectId(),
                    cmd.serviceId(),
                    topic,
                    partitionKey,
                    payloadJson,
                    OutboxStatus.PENDING,
                    0,
                    now,
                    null,
                    null,
                    null,
                    now,
                    null,
                    null,
                    0,
                    0L
            ));
        }

        outboxRepository.insertIgnoreConflicts(outboxEvents);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueIncidentDetected(EnqueueIncidentDetectedCommand cmd) {
        if (cmd == null) {
            return;
        }
        Instant now = Instant.now(clock);
        String topic = config.incidentsDetectedTopic();
        EventId domainEventId = EventId.random();

        IncidentDetectedPayload payload = new IncidentDetectedPayload(
                cmd.candidateId(),
                cmd.episodeId(),
                cmd.ruleId(),
                cmd.ruleRevision(),
                cmd.fingerprint(),
                cmd.severity(),
                cmd.ruleType(),
                cmd.observedValue(),
                cmd.threshold(),
                cmd.windowSeconds(),
                cmd.evidenceLogIds()
        );
        EventEnvelope<IncidentDetectedPayload> envelope = new EventEnvelope<>(
                domainEventId.value(),
                EventType.INCIDENT_DETECTED.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                DETECTION_SOURCE,
                EPISODE_AGGREGATE_TYPE,
                cmd.episodeId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.detectedAt(),
                null,
                cmd.correlationId(),
                null,
                cmd.traceId(),
                payload
        );
        validator.validateEnvelope(envelope);
        String payloadJson = codec.serialize(envelope);
        validator.validateRawSize(payloadJson, config.maxEventBytes());

        String partitionKey = PartitionKeyGenerator.forService(cmd.projectId(), cmd.serviceId());
        OutboxEvent outboxEvent = new OutboxEvent(
                domainEventId.value(),
                EventType.INCIDENT_DETECTED.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                EPISODE_AGGREGATE_TYPE,
                cmd.episodeId(),
                cmd.projectId(),
                cmd.serviceId(),
                topic,
                partitionKey,
                payloadJson,
                OutboxStatus.PENDING,
                0,
                now,
                null,
                null,
                null,
                now,
                null,
                null,
                0,
                0L
        );
        outboxRepository.insertIgnoreConflicts(List.of(outboxEvent));
    }
}
