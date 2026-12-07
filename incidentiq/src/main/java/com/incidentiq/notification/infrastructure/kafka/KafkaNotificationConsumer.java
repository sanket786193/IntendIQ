package com.incidentiq.notification.infrastructure.kafka;

import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort.ParsedEnvelopeHeader;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisCompletedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisFailedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentLifecyclePayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingCompletedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingFailedPayload;
import com.incidentiq.messaging.domain.model.EventType;
import com.incidentiq.notification.application.port.in.ProcessNotificationEventUseCase;
import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.NotificationTriggerEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes domain lifecycle events from Kafka topics (incident, AI analysis, and RAG indexing)
 * using durable consumer receipt idempotency and routes them through {@link ProcessNotificationEventUseCase}.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "notification.enabled"}, havingValue = "true")
public class KafkaNotificationConsumer {

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort messagingConfig;
    private final NotificationConfigPort notificationConfig;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final ProcessNotificationEventUseCase notificationUseCase;
    private final Clock clock;

    public KafkaNotificationConsumer(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort messagingConfig,
            NotificationConfigPort notificationConfig,
            ConsumerReceiptRepositoryPort receiptRepository,
            ProcessNotificationEventUseCase notificationUseCase,
            Clock clock
    ) {
        this.codec = codec;
        this.validator = validator;
        this.messagingConfig = messagingConfig;
        this.notificationConfig = notificationConfig;
        this.receiptRepository = receiptRepository;
        this.notificationUseCase = notificationUseCase;
        this.clock = clock;
    }

    @KafkaListener(
            id = "incidentiq-notification-events-listener",
            topics = {
                    "${incidentiq.messaging.topics.incidents-created}",
                    "${incidentiq.messaging.topics.incidents-updated}",
                    "${incidentiq.messaging.topics.analysis-completed}",
                    "${incidentiq.messaging.topics.analysis-failed}",
                    "${incidentiq.messaging.topics.knowledge-indexing-completed}",
                    "${incidentiq.messaging.topics.knowledge-indexing-failed}"
            },
            groupId = "${incidentiq.notification.consumer.group-id}",
            containerFactory = "notificationKafkaListenerContainerFactory"
    )
    @Transactional
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        validator.validateRawSize(record.value(), messagingConfig.maxEventBytes());
        ParsedEnvelopeHeader header = codec.peekHeader(record.value());
        if (header.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedEventSchemaException(header.eventType(), header.schemaVersion());
        }

        EventType eventType = EventType.fromString(header.eventType());
        boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                notificationConfig.consumerGroupId(),
                header.eventId(),
                record.topic(),
                record.partition(),
                record.offset(),
                Instant.now(clock)
        ));
        if (!claimed) {
            acknowledgment.acknowledge();
            return;
        }

        NotificationTriggerEvent trigger = mapTriggerEvent(eventType, record.value());
        if (trigger != null) {
            notificationUseCase.processTriggerEvent(trigger);
        }
        acknowledgment.acknowledge();
    }

    private NotificationTriggerEvent mapTriggerEvent(EventType eventType, String rawJson) {
        return switch (eventType) {
            case INCIDENT_CREATED, INCIDENT_ACKNOWLEDGED, INCIDENT_ASSIGNED, INCIDENT_UNASSIGNED,
                    INCIDENT_INVESTIGATION_STARTED, INCIDENT_SEVERITY_CHANGED, INCIDENT_MITIGATED,
                    INCIDENT_RESOLVED, INCIDENT_REOPENED, INCIDENT_MERGED -> {
                EventEnvelope<IncidentLifecyclePayload> env = codec.deserializeIncidentLifecycle(rawJson);
                validator.validateEnvelope(env);
                IncidentLifecyclePayload p = env.payload();
                String title = switch (eventType) {
                    case INCIDENT_CREATED -> "New " + p.severity() + " incident " + p.reference();
                    case INCIDENT_ASSIGNED -> "Incident " + p.reference() + " assigned";
                    case INCIDENT_SEVERITY_CHANGED -> "Incident " + p.reference() + " severity changed to " + p.severity();
                    case INCIDENT_RESOLVED -> "Incident " + p.reference() + " resolved";
                    case INCIDENT_REOPENED -> "Incident " + p.reference() + " reopened";
                    default -> "Incident " + p.reference() + " updated (" + p.status() + ")";
                };
                String summary = p.reason() != null && !p.reason().isBlank()
                        ? p.reason()
                        : "Incident " + p.reference() + " transitioned to " + p.status() + " (" + p.severity() + ").";
                Map<String, Object> attrs = new LinkedHashMap<>();
                attrs.put("status", p.status());
                attrs.put("severity", p.severity());
                attrs.put("version", p.version());
                yield new NotificationTriggerEvent(
                        env.eventId(), eventType.name(), env.projectId(), env.serviceId(), env.environment(),
                        "INCIDENT", p.incidentId(), p.incidentId(), p.reference(),
                        NotificationSeverity.fromString(p.severity()), p.assignedTo(), p.previousAssignedTo(),
                        title, summary, "/projects/" + env.projectId() + "/incidents/" + p.incidentId(),
                        env.correlationId(), env.occurredAt(), attrs
                );
            }
            case ANALYSIS_COMPLETED -> {
                EventEnvelope<AnalysisCompletedPayload> env = codec.deserializeAnalysisCompleted(rawJson);
                validator.validateEnvelope(env);
                AnalysisCompletedPayload p = env.payload();
                yield new NotificationTriggerEvent(
                        env.eventId(), eventType.name(), env.projectId(), env.serviceId(), env.environment(),
                        "ANALYSIS", p.analysisId(), p.incidentId(), null, NotificationSeverity.MEDIUM,
                        null, null,
                        "AI Investigation completed (" + p.analysisStatus() + ")",
                        "Provider " + p.provider() + " (" + p.modelName() + ") produced " + p.hypothesisCount() + " hypotheses.",
                        "/projects/" + env.projectId() + "/incidents/" + p.incidentId(),
                        env.correlationId(), env.occurredAt(),
                        Map.of("analysisId", p.analysisId().toString(), "analysisStatus", p.analysisStatus(), "hypothesisCount", p.hypothesisCount())
                );
            }
            case ANALYSIS_FAILED -> {
                EventEnvelope<AnalysisFailedPayload> env = codec.deserializeAnalysisFailed(rawJson);
                validator.validateEnvelope(env);
                AnalysisFailedPayload p = env.payload();
                yield new NotificationTriggerEvent(
                        env.eventId(), eventType.name(), env.projectId(), env.serviceId(), env.environment(),
                        "INVESTIGATION_JOB", p.jobId(), p.incidentId(), null, NotificationSeverity.HIGH,
                        null, null,
                        "AI Investigation failed (" + p.failureCode() + ")",
                        "Investigation job failed after " + p.attemptCount() + " attempt(s) on provider " + p.provider() + ".",
                        "/projects/" + env.projectId() + "/incidents/" + p.incidentId(),
                        env.correlationId(), env.occurredAt(),
                        Map.of("jobId", p.jobId().toString(), "failureCode", p.failureCode())
                );
            }
            case KNOWLEDGE_INDEXING_COMPLETED -> {
                EventEnvelope<KnowledgeIndexingCompletedPayload> env = codec.deserializeKnowledgeIndexingCompleted(rawJson);
                validator.validateEnvelope(env);
                KnowledgeIndexingCompletedPayload p = env.payload();
                yield new NotificationTriggerEvent(
                        env.eventId(), eventType.name(), env.projectId(), env.serviceId(), env.environment(),
                        "KNOWLEDGE_DOCUMENT", p.documentId(), null, null, NotificationSeverity.LOW,
                        null, null,
                        "Knowledge document indexed (rev " + p.revision() + ")",
                        "Indexed " + p.totalChunks() + " chunks using embedding model " + p.embeddingModelKey() + ".",
                        "/projects/" + env.projectId() + "/knowledge",
                        env.correlationId(), env.occurredAt(),
                        Map.of("documentId", p.documentId().toString(), "revision", p.revision(), "totalChunks", p.totalChunks())
                );
            }
            case KNOWLEDGE_INDEXING_FAILED -> {
                EventEnvelope<KnowledgeIndexingFailedPayload> env = codec.deserializeKnowledgeIndexingFailed(rawJson);
                validator.validateEnvelope(env);
                KnowledgeIndexingFailedPayload p = env.payload();
                yield new NotificationTriggerEvent(
                        env.eventId(), eventType.name(), env.projectId(), env.serviceId(), env.environment(),
                        "KNOWLEDGE_DOCUMENT", p.documentId(), null, null, NotificationSeverity.HIGH,
                        null, null,
                        "Knowledge indexing failed (" + p.failureCode() + ")",
                        "Indexing failed for document revision " + p.revision() + " (" + p.failureCode() + ").",
                        "/projects/" + env.projectId() + "/knowledge",
                        env.correlationId(), env.occurredAt(),
                        Map.of("documentId", p.documentId().toString(), "failureCode", p.failureCode())
                );
            }
            default -> null;
        };
    }
}
