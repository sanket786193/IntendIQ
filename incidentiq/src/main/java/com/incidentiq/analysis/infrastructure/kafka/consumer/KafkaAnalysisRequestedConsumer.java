package com.incidentiq.analysis.infrastructure.kafka.consumer;

import com.incidentiq.analysis.application.port.in.ExecuteInvestigationUseCase;
import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort.ParsedEnvelopeHeader;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisRequestedPayload;
import com.incidentiq.messaging.domain.model.EventType;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.RejectedExecutionException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Triggers bounded asynchronous AI investigation execution upon {@code ANALYSIS_REQUESTED}.
 * Never runs LLM calls on the Kafka listener thread; if the bounded executor queue is saturated,
 * the durable job remains safely {@code QUEUED} for {@code BoundedInvestigationWorkerScheduler}.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "ai.enabled"}, havingValue = "true")
public class KafkaAnalysisRequestedConsumer {

    private static final Logger log = LoggerFactory.getLogger(KafkaAnalysisRequestedConsumer.class);

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort messagingConfig;
    private final AnalysisConfigPort analysisConfig;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final ExecuteInvestigationUseCase executeUseCase;
    private final AsyncTaskExecutor workerExecutor;
    private final Clock clock;

    public KafkaAnalysisRequestedConsumer(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort messagingConfig,
            AnalysisConfigPort analysisConfig,
            ConsumerReceiptRepositoryPort receiptRepository,
            ExecuteInvestigationUseCase executeUseCase,
            @Qualifier("analysisWorkerExecutor") AsyncTaskExecutor workerExecutor,
            Clock clock
    ) {
        this.codec = codec;
        this.validator = validator;
        this.messagingConfig = messagingConfig;
        this.analysisConfig = analysisConfig;
        this.receiptRepository = receiptRepository;
        this.executeUseCase = executeUseCase;
        this.workerExecutor = workerExecutor;
        this.clock = clock;
    }

    @KafkaListener(
            id = "incidentiq-ai-analysis-requested-listener",
            topics = "${incidentiq.messaging.topics.analysis-requested}",
            groupId = "${incidentiq.ai.consumer.group-id}-worker",
            containerFactory = "analysisKafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        validator.validateRawSize(record.value(), messagingConfig.maxEventBytes());
        ParsedEnvelopeHeader header = codec.peekHeader(record.value());
        if (!EventType.ANALYSIS_REQUESTED.name().equals(header.eventType())
                || header.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedEventSchemaException(header.eventType(), header.schemaVersion());
        }

        EventEnvelope<AnalysisRequestedPayload> envelope = codec.deserializeAnalysisRequested(record.value());
        validator.validateEnvelope(envelope);

        boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                analysisConfig.consumerGroupId() + "-worker",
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

        AnalysisRequestedPayload p = envelope.payload();
        try {
            workerExecutor.execute(() -> executeUseCase.executeJobById(p.jobId(), "kafka-worker-" + p.jobId()));
        } catch (RejectedExecutionException ex) {
            // Job is already durably QUEUED in PostgreSQL; polling scheduler will claim it cleanly
            log.debug("AI worker executor saturated; jobId={} remains durably QUEUED for polling fallback", p.jobId());
        }
        acknowledgment.acknowledge();
    }
}
