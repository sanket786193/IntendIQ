package com.incidentiq.messaging.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.messaging.application.port.in.ReplayFailedEventUseCase;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.EventReplayException;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventType;
import com.incidentiq.messaging.domain.model.OutboxEvent;
import com.incidentiq.messaging.domain.model.OutboxStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Controlled replay service verifying topic allowlists, schema validity, bounded replay counts,
 * and existing consumer receipts before scheduling a failed outbox event for republication
 * with its original domain {@code eventId}.
 */
@Service
public class EventReplayService implements ReplayFailedEventUseCase {

    private final OutboxRepositoryPort outboxRepository;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort config;
    private final MessagingMetricsPort metrics;
    private final RecordResourceAuditUseCase resourceAuditUseCase;
    private final Clock clock;

    public EventReplayService(
            OutboxRepositoryPort outboxRepository,
            ConsumerReceiptRepositoryPort receiptRepository,
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort config,
            MessagingMetricsPort metrics,
            RecordResourceAuditUseCase resourceAuditUseCase,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.receiptRepository = receiptRepository;
        this.codec = codec;
        this.validator = validator;
        this.config = config;
        this.metrics = metrics;
        this.resourceAuditUseCase = resourceAuditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ReplayResult replayFailedOutboxEvent(UUID outboxEventId, UUID actingAdminUserId, String reason) {
        metrics.recordReplayRequest();
        if (actingAdminUserId == null) {
            metrics.recordReplayFailure();
            throw new EventReplayException(ErrorCode.ACCESS_DENIED, "Authenticated admin user is required for replay");
        }

        OutboxEvent event = outboxRepository.findById(outboxEventId)
                .orElseThrow(() -> {
                    metrics.recordReplayFailure();
                    return new EventReplayException(ErrorCode.RESOURCE_NOT_FOUND, "Outbox event not found");
                });

        if (!config.allowedTopics().contains(event.topic())) {
            failAuditAndCount(actingAdminUserId, event, reason, "disallowed_topic");
            throw new EventReplayException(ErrorCode.VALIDATION_ERROR, "Outbox event topic is not permitted for replay");
        }

        if (event.status() != OutboxStatus.FAILED) {
            failAuditAndCount(actingAdminUserId, event, reason, "invalid_status_" + event.status().name());
            throw new EventReplayException(
                    ErrorCode.CONFLICT,
                    "Only FAILED outbox events can be replayed cleanly (current status=" + event.status() + ")"
            );
        }

        if (event.replayCount() >= config.maxReplayCount()) {
            failAuditAndCount(actingAdminUserId, event, reason, "max_replay_count_exceeded");
            throw new EventReplayException(
                    ErrorCode.CONFLICT,
                    "Outbox event reached maximum permitted replay count of " + config.maxReplayCount()
            );
        }

        try {
            validator.validateRawSize(event.payloadJson(), config.maxEventBytes());
            if (EventType.LOG_INGESTED.name().equals(event.eventType())) {
                EventEnvelope<?> parsed = codec.deserializeLogIngested(event.payloadJson());
                validator.validateEnvelope(parsed);
            } else {
                throw new EventReplayException(ErrorCode.VALIDATION_ERROR, "Unsupported eventType for replay: " + event.eventType());
            }
        } catch (RuntimeException ex) {
            failAuditAndCount(actingAdminUserId, event, reason, "invalid_envelope");
            throw ex;
        }

        if (receiptRepository.existsByConsumerAndEventId(config.consumerGroupId(), event.id())) {
            recordReplayAudit(actingAdminUserId, event, AuditOutcome.SUCCESS, reason, true, event.replayCount());
            metrics.recordReplaySuccess();
            return new ReplayResult(
                    event.id(),
                    event.id(),
                    event.topic(),
                    "SKIPPED_ALREADY_PROCESSED",
                    true,
                    event.replayCount()
            );
        }

        OutboxEvent updated = outboxRepository.prepareFailedForReplay(
                event.id(), config.maxReplayCount(), Instant.now(clock)
        ).orElseThrow(() -> {
            metrics.recordReplayFailure();
            return new EventReplayException(
                    ErrorCode.CONFLICT,
                    "Concurrent state change prevented replay for outbox event " + event.id()
            );
        });

        recordReplayAudit(actingAdminUserId, updated, AuditOutcome.SUCCESS, reason, false, updated.replayCount());
        metrics.recordReplaySuccess();
        return new ReplayResult(
                updated.id(),
                updated.id(),
                updated.topic(),
                updated.status().name(),
                false,
                updated.replayCount()
        );
    }

    private void failAuditAndCount(UUID adminId, OutboxEvent event, String reason, String failureCode) {
        metrics.recordReplayFailure();
        recordReplayAudit(adminId, event, AuditOutcome.FAILURE, reason + " (" + failureCode + ")", false, event.replayCount());
    }

    private void recordReplayAudit(
            UUID adminId,
            OutboxEvent event,
            AuditOutcome outcome,
            String reason,
            boolean skippedAlreadyProcessed,
            int replayCount
    ) {
        resourceAuditUseCase.record(
                adminId,
                event.projectId(),
                event.serviceId(),
                ResourceAuditAction.EVENT_REPLAY_REQUESTED,
                "OUTBOX_EVENT",
                event.id(),
                outcome,
                Map.of(
                        "topic", event.topic(),
                        "eventType", event.eventType(),
                        "replayCount", replayCount,
                        "skippedAlreadyProcessed", skippedAlreadyProcessed,
                        "reason", reason != null ? reason : "manual-replay"
                )
        );
    }
}
