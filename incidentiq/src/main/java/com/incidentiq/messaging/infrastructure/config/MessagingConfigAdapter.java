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
    public String incidentsDetectedDeadLetterTopic() {
        return properties.getTopics().getIncidentsDetectedDeadLetter();
    }

    @Override
    public String incidentsCreatedTopic() {
        return properties.getTopics().getIncidentsCreated();
    }

    @Override
    public String incidentsUpdatedTopic() {
        return properties.getTopics().getIncidentsUpdated();
    }

    @Override
    public String analysisRequestedTopic() {
        return properties.getTopics().getAnalysisRequested();
    }

    @Override
    public String analysisRequestedDeadLetterTopic() {
        return properties.getTopics().getAnalysisRequestedDeadLetter();
    }

    @Override
    public String analysisCompletedTopic() {
        return properties.getTopics().getAnalysisCompleted();
    }

    @Override
    public String analysisFailedTopic() {
        return properties.getTopics().getAnalysisFailed();
    }

    @Override
    public String knowledgeIndexingRequestedTopic() {
        return properties.getTopics().getKnowledgeIndexingRequested();
    }

    @Override
    public String knowledgeIndexingRequestedDeadLetterTopic() {
        return properties.getTopics().getKnowledgeIndexingRequestedDeadLetter();
    }

    @Override
    public String knowledgeIndexingCompletedTopic() {
        return properties.getTopics().getKnowledgeIndexingCompleted();
    }

    @Override
    public String knowledgeIndexingFailedTopic() {
        return properties.getTopics().getKnowledgeIndexingFailed();
    }

    @Override
    public String knowledgeDeletedTopic() {
        return properties.getTopics().getKnowledgeDeleted();
    }

    @Override
    public String notificationsRequestedTopic() {
        return properties.getTopics().getNotificationsRequested();
    }

    @Override
    public String notificationsRequestedDeadLetterTopic() {
        return properties.getTopics().getNotificationsRequestedDeadLetter();
    }

    @Override
    public String notificationsCompletedTopic() {
        return properties.getTopics().getNotificationsCompleted();
    }

    @Override
    public String notificationsFailedTopic() {
        return properties.getTopics().getNotificationsFailed();
    }

    @Override
    public Set<String> allowedTopics() {
        return Set.of(
                properties.getTopics().getLogsIngested(),
                properties.getTopics().getLogsDeadLetter(),
                properties.getTopics().getIncidentsDetected(),
                properties.getTopics().getIncidentsDetectedDeadLetter(),
                properties.getTopics().getIncidentsCreated(),
                properties.getTopics().getIncidentsUpdated(),
                properties.getTopics().getAnalysisRequested(),
                properties.getTopics().getAnalysisRequestedDeadLetter(),
                properties.getTopics().getAnalysisCompleted(),
                properties.getTopics().getAnalysisFailed(),
                properties.getTopics().getKnowledgeIndexingRequested(),
                properties.getTopics().getKnowledgeIndexingRequestedDeadLetter(),
                properties.getTopics().getKnowledgeIndexingCompleted(),
                properties.getTopics().getKnowledgeIndexingFailed(),
                properties.getTopics().getKnowledgeDeleted(),
                properties.getTopics().getNotificationsRequested(),
                properties.getTopics().getNotificationsRequestedDeadLetter(),
                properties.getTopics().getNotificationsCompleted(),
                properties.getTopics().getNotificationsFailed()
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
