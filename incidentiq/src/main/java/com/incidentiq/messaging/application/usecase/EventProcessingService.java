package com.incidentiq.messaging.application.usecase;

import com.incidentiq.messaging.application.handler.EventHandler;
import com.incidentiq.messaging.application.handler.EventHandler.EventContext;
import com.incidentiq.messaging.application.handler.EventHandlerRegistry;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort.ParsedEnvelopeHeader;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.application.service.EventEnvelopeValidator;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import com.incidentiq.messaging.domain.model.EventType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactionally processes consumed Kafka events using the Idempotent Consumer Pattern:
 * receipt insertion and business projection update occur in one atomic PostgreSQL transaction.
 */
@Service
public class EventProcessingService {

    private static final Logger log = LoggerFactory.getLogger(EventProcessingService.class);

    private final EventEnvelopeCodecPort codec;
    private final EventEnvelopeValidator validator;
    private final EventHandlerRegistry handlerRegistry;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final MessagingConfigPort config;
    private final MessagingMetricsPort metrics;
    private final Clock clock;

    public EventProcessingService(
            EventEnvelopeCodecPort codec,
            EventEnvelopeValidator validator,
            EventHandlerRegistry handlerRegistry,
            ConsumerReceiptRepositoryPort receiptRepository,
            MessagingConfigPort config,
            MessagingMetricsPort metrics,
            Clock clock
    ) {
        this.codec = codec;
        this.validator = validator;
        this.handlerRegistry = handlerRegistry;
        this.receiptRepository = receiptRepository;
        this.config = config;
        this.metrics = metrics;
        this.clock = clock;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public ProcessingOutcome processRecord(
            String rawPayload,
            String topic,
            int partition,
            long offset
    ) {
        long startNanos = System.nanoTime();
        try {
            validator.validateRawSize(rawPayload, config.maxEventBytes());
            ParsedEnvelopeHeader header = codec.peekHeader(rawPayload);
            EventHandler<?> rawHandler = handlerRegistry.resolve(header.eventType(), header.schemaVersion());

            EventEnvelope<?> envelope;
            if (EventType.LOG_INGESTED.name().equals(header.eventType())) {
                EventEnvelope<LogIngestedPayload> typed = codec.deserializeLogIngested(rawPayload);
                validator.validateEnvelope(typed);
                envelope = typed;
            } else {
                throw new IllegalStateException("No deserializer configured for eventType=" + header.eventType());
            }

            Instant now = Instant.now(clock);
            String consumerName = config.consumerGroupId();
            boolean inserted = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                    consumerName,
                    envelope.eventId(),
                    topic,
                    partition,
                    offset,
                    now
            ));

            if (!inserted) {
                metrics.recordConsumerDuplicate();
                log.debug("Duplicate event already processed: consumer={} eventId={} partition={} offset={}",
                        consumerName, envelope.eventId(), partition, offset);
                return ProcessingOutcome.DUPLICATE;
            }

            EventHandler<Object> handler = (EventHandler<Object>) rawHandler;
            handler.handle(
                    (EventEnvelope<Object>) envelope,
                    new EventContext(consumerName, topic, partition, offset, now)
            );
            metrics.recordConsumerProcessed();
            return ProcessingOutcome.PROCESSED;
        } catch (RuntimeException ex) {
            metrics.recordConsumerFailure();
            throw ex;
        } finally {
            metrics.recordConsumerProcessingDuration(Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    public enum ProcessingOutcome {
        PROCESSED,
        DUPLICATE
    }
}
