package com.incidentiq.messaging.infrastructure.config;

import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import java.time.Duration;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class MessagingConfigAdapter implements MessagingConfigPort {

    private final MessagingProperties properties;

    public MessagingConfigAdapter(MessagingProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean isMessagingEnabled() {
        return properties.isEnabled();
    }

    @Override
    public String logsIngestedTopic() {
        return properties.getTopics().getLogsIngested();
    }

    @Override
    public String logsDeadLetterTopic() {
        return properties.getTopics().getLogsDeadLetter();
    }

    @Override
    public String incidentsDetectedTopic() {
        return properties.getTopics().getIncidentsDetected();
    }

    @Override
    public Set<String> allowedTopics() {
        return Set.of(
                properties.getTopics().getLogsIngested(),
                properties.getTopics().getLogsDeadLetter(),
                properties.getTopics().getIncidentsDetected()
        );
    }

    @Override
    public int maxEventBytes() {
        return properties.getMaxEventBytes();
    }

    @Override
    public int maxReplayCount() {
        return properties.getMaxReplayCount();
    }

    @Override
    public int outboxBatchSize() {
        return properties.getOutbox().getBatchSize();
    }

    @Override
    public int outboxMaxConcurrentSends() {
        return properties.getOutbox().getMaxConcurrentSends();
    }

    @Override
    public Duration outboxClaimDuration() {
        return properties.getOutbox().getClaimDuration();
    }

    @Override
    public int outboxMaxAttempts() {
        return properties.getOutbox().getMaxAttempts();
    }

    @Override
    public Duration outboxInitialBackoff() {
        return properties.getOutbox().getInitialBackoff();
    }

    @Override
    public Duration outboxMaxBackoff() {
        return properties.getOutbox().getMaxBackoff();
    }

    @Override
    public long outboxBacklogWarningThreshold() {
        return properties.getOutbox().getBacklogWarningThreshold();
    }

    @Override
    public Duration publishedOutboxRetention() {
        return properties.getOutbox().getPublishedRetention();
    }

    @Override
    public int outboxCleanupBatchSize() {
        return properties.getOutbox().getCleanupBatchSize();
    }

    @Override
    public String consumerGroupId() {
        return properties.getConsumer().getGroupId();
    }

    @Override
    public Duration consumerReceiptRetention() {
        return properties.getConsumer().getReceiptRetention();
    }

    @Override
    public int receiptCleanupBatchSize() {
        return properties.getConsumer().getReceiptCleanupBatchSize();
    }
}
