package com.incidentiq.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.messaging.application.handler.EventHandlerRegistry;
import com.incidentiq.messaging.application.handler.LogIngestedEventHandler;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueLogIngestedCommand;
import com.incidentiq.messaging.application.port.in.ReplayFailedEventUseCase.ReplayResult;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.EventPublisherPort;
import com.incidentiq.messaging.application.port.out.EventPublisherPort.PublishResult;
import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort.QueueStats;
import com.incidentiq.messaging.application.port.out.ProcessedLogProjectionRepositoryPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.application.usecase.EventProcessingService;
import com.incidentiq.messaging.application.usecase.EventProcessingService.ProcessingOutcome;
import com.incidentiq.messaging.application.usecase.EventReplayService;
import com.incidentiq.messaging.application.usecase.OutboxEnqueueService;
import com.incidentiq.messaging.application.usecase.OutboxPublishCoordinator;
import com.incidentiq.messaging.domain.exception.DeadLetterPublicationException;
import com.incidentiq.messaging.domain.exception.EventReplayException;
import com.incidentiq.messaging.domain.exception.InvalidEventEnvelopeException;
import com.incidentiq.messaging.domain.exception.RetryableEventProcessingException;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import com.incidentiq.messaging.domain.model.OutboxEvent;
import com.incidentiq.messaging.domain.model.OutboxStatus;
import com.incidentiq.messaging.infrastructure.config.MessagingConfigAdapter;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import com.incidentiq.messaging.infrastructure.kafka.error.KafkaDeadLetterRecoverer;
import com.incidentiq.messaging.infrastructure.kafka.serializer.JacksonEventEnvelopeCodec;
import com.incidentiq.messaging.infrastructure.metrics.MicrometerMessagingMetricsAdapter;
import com.incidentiq.messaging.infrastructure.metrics.OutboxBacklogHealthIndicator;
import com.incidentiq.messaging.infrastructure.scheduler.OutboxAndReceiptRetentionService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.health.contributor.Status;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class OutboxPublisherAndEventProcessingTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-04T11:00:00Z");
    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID ADMIN_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    private Clock clock;
    private MessagingProperties properties;
    private MessagingConfigAdapter configAdapter;
    private ObjectMapper objectMapper;
    private JacksonEventEnvelopeCodec codec;
    private EventEnvelopeValidator validator;
    private OutboxRepositoryPort outboxRepository;
    private ConsumerReceiptRepositoryPort receiptRepository;
    private ProcessedLogProjectionRepositoryPort projectionRepository;
    private EventPublisherPort eventPublisher;
    private RecordResourceAuditUseCase auditUseCase;
    private SimpleMeterRegistry meterRegistry;
    private MessagingMetricsPort metrics;
    private TransactionTemplate directTxTemplate;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        properties = new MessagingProperties();
        configAdapter = new MessagingConfigAdapter(properties);
        objectMapper = new ObjectMapper();
        codec = new JacksonEventEnvelopeCodec(objectMapper);
        validator = new EventEnvelopeValidator();
        outboxRepository = mock(OutboxRepositoryPort.class);
        receiptRepository = mock(ConsumerReceiptRepositoryPort.class);
        projectionRepository = mock(ProcessedLogProjectionRepositoryPort.class);
        eventPublisher = mock(EventPublisherPort.class);
        auditUseCase = mock(RecordResourceAuditUseCase.class);
        meterRegistry = new SimpleMeterRegistry();
        metrics = new MicrometerMessagingMetricsAdapter(meterRegistry, outboxRepository, clock);
        directTxTemplate = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                TransactionStatus status = new SimpleTransactionStatus();
                return action.doInTransaction(status);
            }
        };
    }

    @Test
    void enqueueServiceCreatesPartitionedPendingOutboxEvents() {
        OutboxEnqueueService enqueueService = new OutboxEnqueueService(
                outboxRepository, codec, validator, configAdapter, clock
        );
        UUID logId = UUID.randomUUID();
        enqueueService.enqueue(new EnqueueLogIngestedCommand(
                logId, "client-evt-99", PROJECT_ID, SERVICE_ID, "PRODUCTION",
                "ERROR", "Database timeout", "SQLTimeoutException", "trace-1", "corr-1", FIXED_NOW.minusSeconds(2)
        ));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<OutboxEvent>> captor = ArgumentCaptor.forClass(List.class);
        verify(outboxRepository).insertIgnoreConflicts(captor.capture());

        OutboxEvent created = captor.getValue().getFirst();
        assertThat(created.id()).isNotEqualTo(logId);
        assertThat(created.aggregateId()).isEqualTo(logId);
        assertThat(created.topic()).isEqualTo("incidentiq.logs.ingested.v1");
        assertThat(created.partitionKey()).isEqualTo(PROJECT_ID + ":" + SERVICE_ID);
        assertThat(created.status()).isEqualTo(OutboxStatus.PENDING);
        assertThat(created.attemptCount()).isZero();
    }

    @Test
    void outboxCoordinatorPublishesSchedulesRetriesHandlesExhaustionAndFencing() {
        OutboxPublishCoordinator coordinator = new OutboxPublishCoordinator(
                outboxRepository, eventPublisher, codec, configAdapter, metrics,
                directTxTemplate, clock, "worker-a", () -> 0.5
        );
        Executor directExecutor = Runnable::run;

        OutboxEvent evt1 = sampleOutboxEvent(OutboxStatus.PROCESSING, 0, "incidentiq.logs.ingested.v1");
        OutboxEvent evtRetry = sampleOutboxEvent(OutboxStatus.PROCESSING, 1, "incidentiq.logs.ingested.v1");
        OutboxEvent evtExhausted = sampleOutboxEvent(OutboxStatus.PROCESSING, 9, "incidentiq.logs.ingested.v1");

        when(outboxRepository.claimPendingBatch(eq("worker-a"), any(), eq(FIXED_NOW), any(), anyInt()))
                .thenReturn(List.of(evt1, evtRetry, evtExhausted));
        when(eventPublisher.publish(any(), any(), eq(evt1.id()), any(), eq(1), any(), any(), eq(0), any()))
                .thenReturn(new PublishResult(0, 10L, FIXED_NOW));
        when(outboxRepository.markPublished(eq(evt1.id()), any(), eq(FIXED_NOW)))
                .thenReturn(true);

        when(eventPublisher.publish(any(), any(), eq(evtRetry.id()), any(), eq(1), any(), any(), eq(0), any()))
                .thenThrow(new RetryableEventProcessingException("Kafka timeout"));
        when(outboxRepository.scheduleRetry(eq(evtRetry.id()), any(), eq(2), any(), anyString()))
                .thenReturn(true);

        when(eventPublisher.publish(any(), any(), eq(evtExhausted.id()), any(), eq(1), any(), any(), eq(0), any()))
                .thenThrow(new RetryableEventProcessingException("Broker unreachable password=secret"));
        when(outboxRepository.markFailed(eq(evtExhausted.id()), any(), eq(10), anyString()))
                .thenReturn(true);

        int count = coordinator.publishNextBatch(directExecutor);

        assertThat(count).isEqualTo(3);
        assertThat(meterRegistry.get("incidentiq.outbox.published").counter().count()).isEqualTo(1.0);
        assertThat(meterRegistry.get("incidentiq.outbox.retries").counter().count()).isEqualTo(1.0);
        assertThat(meterRegistry.get("incidentiq.outbox.publish.failures").counter().count()).isEqualTo(2.0);

        verify(outboxRepository).scheduleRetry(
                eq(evtRetry.id()), any(), eq(2), eq(FIXED_NOW.plusSeconds(2)), anyString()
        );
        ArgumentCaptor<String> errCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxRepository).markFailed(eq(evtExhausted.id()), any(), eq(10), errCaptor.capture());
        assertThat(errCaptor.getValue()).doesNotContain("secret");

        // Stale claim fencing check
        when(outboxRepository.claimPendingBatch(eq("worker-a"), any(), eq(FIXED_NOW), any(), anyInt()))
                .thenReturn(List.of(evt1));
        when(outboxRepository.markPublished(eq(evt1.id()), any(), eq(FIXED_NOW))).thenReturn(false);
        coordinator.publishNextBatch(directExecutor);
        assertThat(meterRegistry.get("incidentiq.outbox.published").counter().count()).isEqualTo(1.0);
    }

    @Test
    void consumerServiceProcessesOnceSkipsDuplicatesAndRejectsInvalidPayloads() {
        EventProcessingService processor = new EventProcessingService(
                codec, validator, new EventHandlerRegistry(List.of(new LogIngestedEventHandler(projectionRepository))),
                receiptRepository, configAdapter, metrics, clock
        );

        OutboxEvent outbox = sampleOutboxEvent(OutboxStatus.PENDING, 0, "incidentiq.logs.ingested.v1");
        when(receiptRepository.recordReceiptIfAbsent(any())).thenReturn(true, false);

        assertThat(processor.processRecord(outbox.payloadJson(), "incidentiq.logs.ingested.v1", 1, 5L))
                .isEqualTo(ProcessingOutcome.PROCESSED);
        assertThat(processor.processRecord(outbox.payloadJson(), "incidentiq.logs.ingested.v1", 1, 5L))
                .isEqualTo(ProcessingOutcome.DUPLICATE);

        verify(projectionRepository, org.mockito.Mockito.times(1)).saveProjection(any());
        assertThat(meterRegistry.get("incidentiq.kafka.consumer.processed").counter().count()).isEqualTo(1.0);
        assertThat(meterRegistry.get("incidentiq.kafka.consumer.duplicates").counter().count()).isEqualTo(1.0);

        assertThatThrownBy(() -> processor.processRecord("{\"bad\":true}", "incidentiq.logs.ingested.v1", 0, 6L))
                .isInstanceOf(InvalidEventEnvelopeException.class);
        verify(receiptRepository, org.mockito.Mockito.times(2)).recordReceiptIfAbsent(any());
    }

    @Test
    void replayServiceValidatesLimitsChecksReceiptsPreservesEventIdAndAudits() {
        EventReplayService replayService = new EventReplayService(
                outboxRepository, receiptRepository, codec, validator, configAdapter, metrics, auditUseCase, clock
        );

        OutboxEvent failed = sampleOutboxEvent(OutboxStatus.FAILED, 10, "incidentiq.logs.ingested.v1");
        OutboxEvent replayed = new OutboxEvent(
                failed.id(), failed.eventType(), failed.schemaVersion(), failed.aggregateType(), failed.aggregateId(),
                failed.projectId(), failed.serviceId(), failed.topic(), failed.partitionKey(), failed.payloadJson(),
                OutboxStatus.PENDING, 0, FIXED_NOW, null, null, null, failed.createdAt(), null, null, 1, 1L
        );

        when(outboxRepository.findById(failed.id())).thenReturn(Optional.of(failed));
        when(receiptRepository.existsByConsumerAndEventId(configAdapter.consumerGroupId(), failed.id()))
                .thenReturn(false);
        when(outboxRepository.prepareFailedForReplay(failed.id(), 5, FIXED_NOW)).thenReturn(Optional.of(replayed));

        ReplayResult res = replayService.replayFailedOutboxEvent(failed.id(), ADMIN_ID, "Broker recovered");
        assertThat(res.eventId()).isEqualTo(failed.id());
        assertThat(res.skippedAlreadyProcessed()).isFalse();
        assertThat(res.replayCount()).isEqualTo(1);
        verify(auditUseCase).record(
                eq(ADMIN_ID), eq(PROJECT_ID), eq(SERVICE_ID),
                eq(ResourceAuditAction.EVENT_REPLAY_REQUESTED), eq("OUTBOX_EVENT"), eq(failed.id()),
                eq(AuditOutcome.SUCCESS), any()
        );

        // Already processed -> skip without mutation
        when(receiptRepository.existsByConsumerAndEventId(configAdapter.consumerGroupId(), failed.id()))
                .thenReturn(true);
        ReplayResult skipped = replayService.replayFailedOutboxEvent(failed.id(), ADMIN_ID, "Duplicate check");
        assertThat(skipped.skippedAlreadyProcessed()).isTrue();
        assertThat(skipped.status()).isEqualTo("SKIPPED_ALREADY_PROCESSED");

        // Non-FAILED rejected
        OutboxEvent published = sampleOutboxEvent(OutboxStatus.PUBLISHED, 1, "incidentiq.logs.ingested.v1");
        when(outboxRepository.findById(published.id())).thenReturn(Optional.of(published));
        assertThatThrownBy(() -> replayService.replayFailedOutboxEvent(published.id(), ADMIN_ID, "bad"))
                .isInstanceOf(EventReplayException.class)
                .extracting(e -> ((EventReplayException) e).getErrorCode())
                .isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    @SuppressWarnings("unchecked")
    void deadLetterRecovererSanitizesUntrustedPayloadsAndThrowsIfDltFails() throws Exception {
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        KafkaDeadLetterRecoverer recoverer = new KafkaDeadLetterRecoverer(
                kafkaTemplate, properties, codec, metrics, objectMapper, clock
        );

        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        ConsumerRecord<String, String> brokenRecord = new ConsumerRecord<>(
                "incidentiq.logs.ingested.v1", 2, 42L, "k", "{corrupt-password=secret"
        );
        recoverer.accept(brokenRecord, new InvalidEventEnvelopeException("Invalid JSON password=secret"));

        ArgumentCaptor<ProducerRecord<String, String>> dltCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(dltCaptor.capture());
        ProducerRecord<String, String> dltRecord = dltCaptor.getValue();
        assertThat(dltRecord.topic()).isEqualTo("incidentiq.logs.ingested.v1.DLT");
        assertThat(dltRecord.partition()).isEqualTo(2);

        JsonNode dltJson = objectMapper.readTree(dltRecord.value());
        assertThat(dltJson.get("originalPayload").asText()).isEqualTo("[UNTRUSTED_OR_INVALID_PAYLOAD_OMITTED]");
        assertThat(dltJson.get("sanitizedError").asText()).doesNotContain("secret");
        assertThat(meterRegistry.get("incidentiq.kafka.consumer.deadletter").counter().count()).isEqualTo(1.0);

        // Scenario G: DLT send failure must propagate loudly so offset is not committed
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Broker down")));
        assertThatThrownBy(() -> recoverer.accept(brokenRecord, new RuntimeException("DB fail")))
                .isInstanceOf(DeadLetterPublicationException.class);
    }

    @Test
    void retentionAndBacklogHealthIndicatorEnforceBoundsAndThresholds() {
        OutboxAndReceiptRetentionService retentionService = new OutboxAndReceiptRetentionService(
                outboxRepository, receiptRepository, metrics, properties, directTxTemplate, clock
        );
        when(outboxRepository.deletePublishedOlderThanBatch(eq(FIXED_NOW.minus(Duration.ofDays(7))), anyInt()))
                .thenReturn(40);
        when(receiptRepository.deleteOlderThanBatch(eq(FIXED_NOW.minus(Duration.ofDays(30))), anyInt()))
                .thenReturn(15);

        assertThat(retentionService.purgePublishedOutbox()).isEqualTo(40L);
        assertThat(retentionService.purgeExpiredReceipts()).isEqualTo(15L);
        assertThat(meterRegistry.get("incidentiq.outbox.retention.deleted").counter().count()).isEqualTo(40.0);
        assertThat(meterRegistry.get("incidentiq.kafka.consumer.receipt.retention.deleted").counter().count()).isEqualTo(15.0);

        when(outboxRepository.loadQueueStats()).thenReturn(
                new QueueStats(12_500L, 10L, 2L, FIXED_NOW.minusSeconds(120))
        );
        OutboxBacklogHealthIndicator indicator = new OutboxBacklogHealthIndicator(outboxRepository, properties, clock);
        var health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails())
                .containsEntry("messagingState", "DEGRADED")
                .containsEntry("pendingCount", 12_500L)
                .containsEntry("oldestPendingAgeSeconds", 120L);
        verify(outboxRepository, never()).claimPendingBatch(any(), any(), any(), any(), anyInt());
        verify(outboxRepository, never()).prepareFailedForReplay(any(), anyInt(), any());
    }

    private OutboxEvent sampleOutboxEvent(OutboxStatus status, int attemptCount, String topic) {
        UUID eventId = UUID.randomUUID();
        UUID logId = UUID.randomUUID();
        EventEnvelope<LogIngestedPayload> env = new EventEnvelope<>(
                eventId, "LOG_INGESTED", 1, "incidentiq.ingestion", "LOG_EVENT",
                logId, PROJECT_ID, SERVICE_ID, "PRODUCTION", FIXED_NOW, null,
                "corr-1", null, "trace-1",
                new LogIngestedPayload(logId, "client-1", "ERROR", "Database failure", "SQLException", FIXED_NOW)
        );
        return new OutboxEvent(
                eventId, "LOG_INGESTED", 1, "LOG_EVENT", logId, PROJECT_ID, SERVICE_ID,
                topic, PROJECT_ID + ":" + SERVICE_ID, codec.serialize(env), status, attemptCount,
                FIXED_NOW, null, null, null, FIXED_NOW.minusSeconds(5), null, null, 0, 0L
        );
    }
}
