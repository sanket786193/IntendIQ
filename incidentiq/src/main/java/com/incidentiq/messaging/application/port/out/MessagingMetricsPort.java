package com.incidentiq.messaging.application.port.out;

import java.time.Duration;

public interface MessagingMetricsPort {

    void recordOutboxPublished();

    void recordOutboxPublishFailure();

    void recordOutboxRetry();

    void recordOutboxPublishDuration(Duration duration);

    void recordConsumerProcessed();

    void recordConsumerDuplicate();

    void recordConsumerFailure();

    void recordConsumerRetry();

    void recordConsumerDeadLetter();

    void recordConsumerProcessingDuration(Duration duration);

    void recordReplayRequest();

    void recordReplaySuccess();

    void recordReplayFailure();

    void recordOutboxRetentionDeleted(long count);

    void recordReceiptRetentionDeleted(long count);
}
