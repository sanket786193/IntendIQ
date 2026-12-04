package com.incidentiq.messaging.infrastructure.kafka.consumer;

import com.incidentiq.messaging.application.usecase.EventProcessingService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Infrastructure adapter receiving raw JSON envelopes from Kafka and delegating
 * strictly to {@link EventProcessingService}. Commits Kafka offsets only after
 * the database transaction succeeds.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq.messaging", name = {"enabled", "consumer.enabled"}, havingValue = "true")
public class KafkaLogIngestedConsumer {

    private final EventProcessingService processingService;

    public KafkaLogIngestedConsumer(EventProcessingService processingService) {
        this.processingService = processingService;
    }

    @KafkaListener(
            id = "incidentiq-logs-ingested-listener",
            topics = "${incidentiq.messaging.topics.logs-ingested}",
            groupId = "${incidentiq.messaging.consumer.group-id}",
            containerFactory = "incidentIqKafkaListenerContainerFactory"
    )
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        processingService.processRecord(
                record.value(),
                record.topic(),
                record.partition(),
                record.offset()
        );
        acknowledgment.acknowledge();
    }
}
