package com.incidentiq.messaging.application.port.out;

import java.time.Duration;
import java.util.Set;

public interface MessagingConfigPort {

    boolean isMessagingEnabled();

    String logsIngestedTopic();

    String logsDeadLetterTopic();

    String incidentsDetectedTopic();

    String incidentsDetectedDeadLetterTopic();

    String incidentsCreatedTopic();

    String incidentsUpdatedTopic();

    String analysisRequestedTopic();

    String analysisRequestedDeadLetterTopic();

    String analysisCompletedTopic();

    String analysisFailedTopic();

    String knowledgeIndexingRequestedTopic();

    String knowledgeIndexingRequestedDeadLetterTopic();

    String knowledgeIndexingCompletedTopic();

    String knowledgeIndexingFailedTopic();

    String knowledgeDeletedTopic();

    default String notificationsRequestedTopic() { return "incidentiq.notifications.requested.v1"; }

    default String notificationsRequestedDeadLetterTopic() { return "incidentiq.notifications.requested.v1.DLT"; }

    default String notificationsCompletedTopic() { return "incidentiq.notifications.completed.v1"; }

    default String notificationsFailedTopic() { return "incidentiq.notifications.failed.v1"; }

    Set<String> allowedTopics();

    int maxEventBytes();

    int maxReplayCount();

    int outboxBatchSize();

    int outboxMaxConcurrentSends();

    Duration outboxClaimDuration();

    int outboxMaxAttempts();

    Duration outboxInitialBackoff();

    Duration outboxMaxBackoff();

    long outboxBacklogWarningThreshold();

    Duration publishedOutboxRetention();

    int outboxCleanupBatchSize();

    String consumerGroupId();

    Duration consumerReceiptRetention();

    int receiptCleanupBatchSize();
}
