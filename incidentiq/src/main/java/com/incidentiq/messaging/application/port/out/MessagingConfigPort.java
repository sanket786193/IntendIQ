package com.incidentiq.messaging.application.port.out;

import java.time.Duration;
import java.util.Set;

public interface MessagingConfigPort {

    boolean isMessagingEnabled();

    String logsIngestedTopic();

    String logsDeadLetterTopic();

    String incidentsDetectedTopic();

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
