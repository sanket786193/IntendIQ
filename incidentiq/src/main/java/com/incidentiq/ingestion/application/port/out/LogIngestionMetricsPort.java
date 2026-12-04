package com.incidentiq.ingestion.application.port.out;

import java.time.Duration;

public interface LogIngestionMetricsPort {

    void recordRequest(String mode, String outcome);

    void recordEventsReceived(String mode, int count);

    void recordEventsInserted(String mode, int count);

    void recordEventsRejected(String mode, int count);

    void recordEventsDuplicate(String mode, int count);

    void recordEventsConflict(String mode, int count);

    void recordAuthenticationFailure();

    void recordRateLimitRejection();

    void recordRequestDuration(String mode, Duration duration);

    void recordDatabaseDuration(String mode, Duration duration);

    void recordBatchSize(int size);

    void recordRetentionDeleted(long count);
}
