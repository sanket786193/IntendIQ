package com.incidentiq.messaging.application.usecase;

import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisCompletedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisFailedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisRequestedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentDetectedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentLifecyclePayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeDocumentDeletedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingCompletedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingFailedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingRequestedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.NotificationEventPayload;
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
    private static final String INCIDENT_SOURCE = "incidentiq.incident";
    private static final String ANALYSIS_SOURCE = "incidentiq.analysis";
    private static final String RAG_SOURCE = "incidentiq.rag";
    private static final String LOG_AGGREGATE_TYPE = "LOG_EVENT";
    private static final String EPISODE_AGGREGATE_TYPE = "DETECTION_EPISODE";
    private static final String INCIDENT_AGGREGATE_TYPE = "INCIDENT";
    private static final String INVESTIGATION_AGGREGATE_TYPE = "INVESTIGATION";
    private static final String KNOWLEDGE_AGGREGATE_TYPE = "KNOWLEDGE_DOCUMENT";
    private static final String NOTIFICATION_SOURCE = "incidentiq.notification";
    private static final String NOTIFICATION_AGGREGATE_TYPE = "NOTIFICATION_DELIVERY";
    private static final java.util.UUID GLOBAL_SERVICE_ID =
            java.util.UUID.fromString("00000000-0000-0000-0000-000000000000");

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

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueIncidentLifecycleEvent(EnqueueIncidentLifecycleCommand cmd) {
        if (cmd == null) {
            return;
        }
        EventType eventType = EventType.fromString(cmd.eventType());
        Instant now = Instant.now(clock);
        String topic = eventType == EventType.INCIDENT_CREATED
                ? config.incidentsCreatedTopic()
                : config.incidentsUpdatedTopic();
        EventId domainEventId = EventId.random();

        IncidentLifecyclePayload payload = new IncidentLifecyclePayload(
                cmd.incidentId(),
                cmd.reference(),
                cmd.severity(),
                cmd.previousSeverity(),
                cmd.status(),
                cmd.previousStatus(),
                cmd.source(),
                cmd.assignedTo(),
                cmd.previousAssignedTo(),
                cmd.detectionCandidateId(),
                cmd.detectionEpisodeId(),
                cmd.targetIncidentId(),
                cmd.reopenCount(),
                cmd.reason(),
                cmd.aggregateVersion()
        );
        EventEnvelope<IncidentLifecyclePayload> envelope = new EventEnvelope<>(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                INCIDENT_SOURCE,
                INCIDENT_AGGREGATE_TYPE,
                cmd.incidentId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.occurredAt(),
                null,
                cmd.correlationId(),
                cmd.causationId(),
                null,
                payload
        );
        validator.validateEnvelope(envelope);
        String payloadJson = codec.serialize(envelope);
        validator.validateRawSize(payloadJson, config.maxEventBytes());

        String partitionKey = PartitionKeyGenerator.forService(cmd.projectId(), cmd.serviceId());
        OutboxEvent outboxEvent = new OutboxEvent(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                INCIDENT_AGGREGATE_TYPE,
                cmd.incidentId(),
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
                0L,
                cmd.aggregateVersion()
        );
        outboxRepository.insertIgnoreConflicts(List.of(outboxEvent));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueAnalysisRequested(EnqueueAnalysisRequestedCommand cmd) {
        if (cmd == null) {
            return;
        }
        AnalysisRequestedPayload payload = new AnalysisRequestedPayload(
                cmd.jobId(),
                cmd.incidentId(),
                cmd.triggerType(),
                cmd.investigationType(),
                cmd.provider(),
                cmd.modelName(),
                cmd.promptVersion()
        );
        enqueueAnalysisEvent(
                EventType.ANALYSIS_REQUESTED,
                config.analysisRequestedTopic(),
                cmd.jobId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.correlationId(),
                cmd.causationId(),
                cmd.occurredAt(),
                0L,
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueAnalysisCompleted(EnqueueAnalysisCompletedCommand cmd) {
        if (cmd == null) {
            return;
        }
        AnalysisCompletedPayload payload = new AnalysisCompletedPayload(
                cmd.analysisId(),
                cmd.incidentId(),
                cmd.jobId(),
                cmd.status(),
                cmd.analysisStatus(),
                cmd.hypothesisCount(),
                cmd.provider(),
                cmd.modelName()
        );
        enqueueAnalysisEvent(
                EventType.ANALYSIS_COMPLETED,
                config.analysisCompletedTopic(),
                cmd.jobId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.correlationId(),
                cmd.causationId(),
                cmd.occurredAt(),
                cmd.jobVersion(),
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueAnalysisFailed(EnqueueAnalysisFailedCommand cmd) {
        if (cmd == null) {
            return;
        }
        AnalysisFailedPayload payload = new AnalysisFailedPayload(
                cmd.jobId(),
                cmd.incidentId(),
                cmd.failureCode(),
                cmd.attemptCount(),
                cmd.provider(),
                cmd.modelName()
        );
        enqueueAnalysisEvent(
                EventType.ANALYSIS_FAILED,
                config.analysisFailedTopic(),
                cmd.jobId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.correlationId(),
                cmd.causationId(),
                cmd.occurredAt(),
                cmd.jobVersion(),
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueKnowledgeIndexingRequested(EnqueueKnowledgeIndexingRequestedCommand cmd) {
        if (cmd == null) {
            return;
        }
        KnowledgeIndexingRequestedPayload payload = new KnowledgeIndexingRequestedPayload(
                cmd.documentId(),
                cmd.documentVersionId(),
                cmd.indexingJobId(),
                cmd.revision(),
                cmd.documentType(),
                cmd.sourceType()
        );
        enqueueKnowledgeEvent(
                EventType.KNOWLEDGE_INDEXING_REQUESTED,
                config.knowledgeIndexingRequestedTopic(),
                cmd.documentId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.correlationId(),
                cmd.causationId(),
                cmd.occurredAt(),
                cmd.revision(),
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueKnowledgeIndexingCompleted(EnqueueKnowledgeIndexingCompletedCommand cmd) {
        if (cmd == null) {
            return;
        }
        KnowledgeIndexingCompletedPayload payload = new KnowledgeIndexingCompletedPayload(
                cmd.documentId(),
                cmd.documentVersionId(),
                cmd.indexingJobId(),
                cmd.revision(),
                cmd.totalChunks(),
                cmd.embeddingModelKey()
        );
        enqueueKnowledgeEvent(
                EventType.KNOWLEDGE_INDEXING_COMPLETED,
                config.knowledgeIndexingCompletedTopic(),
                cmd.documentId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.correlationId(),
                cmd.causationId(),
                cmd.occurredAt(),
                cmd.revision(),
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueKnowledgeIndexingFailed(EnqueueKnowledgeIndexingFailedCommand cmd) {
        if (cmd == null) {
            return;
        }
        KnowledgeIndexingFailedPayload payload = new KnowledgeIndexingFailedPayload(
                cmd.documentId(),
                cmd.documentVersionId(),
                cmd.indexingJobId(),
                cmd.revision(),
                cmd.failureCode()
        );
        enqueueKnowledgeEvent(
                EventType.KNOWLEDGE_INDEXING_FAILED,
                config.knowledgeIndexingFailedTopic(),
                cmd.documentId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.correlationId(),
                cmd.causationId(),
                cmd.occurredAt(),
                cmd.revision(),
                payload
        );
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueKnowledgeDocumentDeleted(EnqueueKnowledgeDocumentDeletedCommand cmd) {
        if (cmd == null) {
            return;
        }
        KnowledgeDocumentDeletedPayload payload = new KnowledgeDocumentDeletedPayload(
                cmd.documentId(),
                cmd.deletedBy(),
                cmd.reason()
        );
        enqueueKnowledgeEvent(
                EventType.KNOWLEDGE_DOCUMENT_DELETED,
                config.knowledgeDeletedTopic(),
                cmd.documentId(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.correlationId(),
                cmd.causationId(),
                cmd.occurredAt(),
                cmd.version(),
                payload
        );
    }

    private <P> void enqueueKnowledgeEvent(
            EventType eventType,
            String topic,
            java.util.UUID documentId,
            java.util.UUID projectId,
            java.util.UUID serviceId,
            String environment,
            String correlationId,
            java.util.UUID causationId,
            Instant occurredAt,
            long eventSequence,
            P payload
    ) {
        Instant now = Instant.now(clock);
        EventId domainEventId = EventId.random();
        java.util.UUID effectiveServiceId = serviceId != null ? serviceId : GLOBAL_SERVICE_ID;
        String effectiveEnvironment = (environment != null && !environment.isBlank()) ? environment : "PROJECT";
        EventEnvelope<P> envelope = new EventEnvelope<>(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                RAG_SOURCE,
                KNOWLEDGE_AGGREGATE_TYPE,
                documentId,
                projectId,
                effectiveServiceId,
                effectiveEnvironment,
                occurredAt,
                null,
                correlationId,
                causationId,
                null,
                payload
        );
        validator.validateEnvelope(envelope);
        String payloadJson = codec.serialize(envelope);
        validator.validateRawSize(payloadJson, config.maxEventBytes());

        String partitionKey = PartitionKeyGenerator.forService(projectId, effectiveServiceId);
        OutboxEvent outboxEvent = new OutboxEvent(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                KNOWLEDGE_AGGREGATE_TYPE,
                documentId,
                projectId,
                effectiveServiceId,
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
                0L,
                eventSequence
        );
        outboxRepository.insertIgnoreConflicts(List.of(outboxEvent));
    }

    private <P> void enqueueAnalysisEvent(
            EventType eventType,
            String topic,
            java.util.UUID jobId,
            java.util.UUID projectId,
            java.util.UUID serviceId,
            String environment,
            String correlationId,
            java.util.UUID causationId,
            Instant occurredAt,
            long eventSequence,
            P payload
    ) {
        Instant now = Instant.now(clock);
        EventId domainEventId = EventId.random();
        EventEnvelope<P> envelope = new EventEnvelope<>(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                ANALYSIS_SOURCE,
                INVESTIGATION_AGGREGATE_TYPE,
                jobId,
                projectId,
                serviceId,
                environment,
                occurredAt,
                null,
                correlationId,
                causationId,
                null,
                payload
        );
        validator.validateEnvelope(envelope);
        String payloadJson = codec.serialize(envelope);
        validator.validateRawSize(payloadJson, config.maxEventBytes());

        String partitionKey = PartitionKeyGenerator.forService(projectId, serviceId);
        OutboxEvent outboxEvent = new OutboxEvent(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                INVESTIGATION_AGGREGATE_TYPE,
                jobId,
                projectId,
                serviceId,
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
                0L,
                eventSequence
        );
        outboxRepository.insertIgnoreConflicts(List.of(outboxEvent));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueNotificationEvent(EnqueueNotificationEventCommand cmd) {
        if (cmd == null) {
            return;
        }
        EventType eventType = EventType.fromString(cmd.eventType());
        String topic = switch (eventType) {
            case NOTIFICATION_REQUESTED -> config.notificationsRequestedTopic();
            case NOTIFICATION_COMPLETED -> config.notificationsCompletedTopic();
            case NOTIFICATION_FAILED -> config.notificationsFailedTopic();
            default -> throw new IllegalArgumentException("Unsupported notification eventType: " + eventType);
        };
        NotificationEventPayload payload = new NotificationEventPayload(
                cmd.deliveryId(),
                cmd.notificationId(),
                cmd.channelType(),
                cmd.sourceEventType(),
                cmd.sourceEventId(),
                cmd.status(),
                cmd.failureCode()
        );
        Instant now = Instant.now(clock);
        EventId domainEventId = EventId.random();
        EventEnvelope<NotificationEventPayload> envelope = new EventEnvelope<>(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                NOTIFICATION_SOURCE,
                NOTIFICATION_AGGREGATE_TYPE,
                cmd.deliveryId(),
                cmd.projectId(),
                GLOBAL_SERVICE_ID,
                "PROJECT",
                cmd.occurredAt(),
                null,
                cmd.correlationId(),
                cmd.causationId(),
                null,
                payload
        );
        validator.validateEnvelope(envelope);
        String payloadJson = codec.serialize(envelope);
        validator.validateRawSize(payloadJson, config.maxEventBytes());
        String partitionKey = PartitionKeyGenerator.forService(cmd.projectId(), GLOBAL_SERVICE_ID);
        OutboxEvent outboxEvent = new OutboxEvent(
                domainEventId.value(),
                eventType.name(),
                EventEnvelope.CURRENT_SCHEMA_VERSION,
                NOTIFICATION_AGGREGATE_TYPE,
                cmd.deliveryId(),
                cmd.projectId(),
                GLOBAL_SERVICE_ID,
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
                0L,
                cmd.eventSequence()
        );
        outboxRepository.insertIgnoreConflicts(List.of(outboxEvent));
    }
}
