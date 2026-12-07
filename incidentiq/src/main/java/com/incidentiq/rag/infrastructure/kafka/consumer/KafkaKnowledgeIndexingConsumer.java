package com.incidentiq.rag.infrastructure.kafka.consumer;

import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort.ParsedEnvelopeHeader;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingRequestedPayload;
import com.incidentiq.messaging.domain.model.EventType;
import com.incidentiq.rag.application.port.in.ExecuteIndexingUseCase;
import com.incidentiq.rag.application.port.out.RagConfigPort;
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
 * Triggers bounded asynchronous document indexing on {@code KNOWLEDGE_INDEXING_REQUESTED}.
 * Never runs embedding API calls on the Kafka listener thread.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq", name = {"messaging.enabled", "rag.enabled"}, havingValue = "true")
public class KafkaKnowledgeIndexingConsumer {

    private static final Logger log = LoggerFactory.getLogger(KafkaKnowledgeIndexingConsumer.class);

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final MessagingConfigPort messagingConfig;
    private final RagConfigPort ragConfig;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final ExecuteIndexingUseCase executeUseCase;
    private final AsyncTaskExecutor workerExecutor;
    private final Clock clock;

    public KafkaKnowledgeIndexingConsumer(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            MessagingConfigPort messagingConfig,
            RagConfigPort ragConfig,
            ConsumerReceiptRepositoryPort receiptRepository,
            ExecuteIndexingUseCase executeUseCase,
            @Qualifier("ragIndexingWorkerExecutor") AsyncTaskExecutor workerExecutor,
            Clock clock
    ) {
        this.codec = codec;
        this.validator = validator;
        this.messagingConfig = messagingConfig;
        this.ragConfig = ragConfig;
        this.receiptRepository = receiptRepository;
        this.executeUseCase = executeUseCase;
        this.workerExecutor = workerExecutor;
        this.clock = clock;
    }

    @KafkaListener(
            id = "incidentiq-rag-indexing-requested-listener",
            topics = "${incidentiq.messaging.topics.knowledge-indexing-requested}",
            groupId = "${incidentiq.rag.consumer.indexing-group-id}",
            containerFactory = "ragKafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        validator.validateRawSize(record.value(), messagingConfig.maxEventBytes());
        ParsedEnvelopeHeader header = codec.peekHeader(record.value());
        if (!EventType.KNOWLEDGE_INDEXING_REQUESTED.name().equals(header.eventType())
                || header.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedEventSchemaException(header.eventType(), header.schemaVersion());
        }

        EventEnvelope<KnowledgeIndexingRequestedPayload> envelope = codec.deserializeKnowledgeIndexingRequested(record.value());
        validator.validateEnvelope(envelope);

        boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                ragConfig.indexingConsumerGroupId(),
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

        KnowledgeIndexingRequestedPayload p = envelope.payload();
        try {
            workerExecutor.execute(() -> executeUseCase.executeJobById(
                    p.indexingJobId(), "kafka-rag-worker-" + p.indexingJobId()
            ));
        } catch (RejectedExecutionException ex) {
            log.debug("RAG indexing worker pool saturated; jobId={} stays durably QUEUED for scheduler", p.indexingJobId());
        }
        acknowledgment.acknowledge();
    }
}
