package com.incidentiq.ingestion.infrastructure.metrics;

import com.incidentiq.ingestion.application.port.out.LogIngestionMetricsPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Micrometer metrics adapter using strictly bounded low-cardinality tags
 * ({@code mode}, {@code outcome}) without unbounded IDs or sensitive data.
 */
@Component
public class MicrometerLogIngestionMetricsAdapter implements LogIngestionMetricsPort {

    private final MeterRegistry meterRegistry;
    private final Counter authFailures;
    private final Counter rateLimitRejections;
    private final Counter retentionDeleted;
    private final DistributionSummary batchSizeSummary;

    public MicrometerLogIngestionMetricsAdapter(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.authFailures = Counter.builder("incidentiq.ingestion.authentication.failures")
                .description("Total failed service API key authentication attempts")
                .register(meterRegistry);
        this.rateLimitRejections = Counter.builder("incidentiq.ingestion.rate_limit.rejections")
                .description("Total ingestion requests rejected due to rate or concurrency limits")
                .register(meterRegistry);
        this.retentionDeleted = Counter.builder("incidentiq.ingestion.retention.deleted")
                .description("Total expired log events deleted by retention cleanup")
                .register(meterRegistry);
        this.batchSizeSummary = DistributionSummary.builder("incidentiq.ingestion.batch.size")
                .description("Distribution of incoming batch ingestion event counts")
                .register(meterRegistry);
    }

    @Override
    public void recordRequest(String mode, String outcome) {
        Counter.builder("incidentiq.ingestion.requests")
                .tag("mode", mode)
                .tag("outcome", outcome)
                .register(meterRegistry)
                .increment();
    }

    @Override
    public void recordEventsReceived(String mode, int count) {
        Counter.builder("incidentiq.ingestion.events.received")
                .tag("mode", mode)
                .register(meterRegistry)
                .increment(count);
    }

    @Override
    public void recordEventsInserted(String mode, int count) {
        Counter.builder("incidentiq.ingestion.events.inserted")
                .tag("mode", mode)
                .register(meterRegistry)
                .increment(count);
    }

    @Override
    public void recordEventsRejected(String mode, int count) {
        Counter.builder("incidentiq.ingestion.events.rejected")
                .tag("mode", mode)
                .register(meterRegistry)
                .increment(count);
    }

    @Override
    public void recordEventsDuplicate(String mode, int count) {
        Counter.builder("incidentiq.ingestion.events.duplicate")
                .tag("mode", mode)
                .register(meterRegistry)
                .increment(count);
    }

    @Override
    public void recordEventsConflict(String mode, int count) {
        Counter.builder("incidentiq.ingestion.events.conflict")
                .tag("mode", mode)
                .register(meterRegistry)
                .increment(count);
    }

    @Override
    public void recordAuthenticationFailure() {
        authFailures.increment();
    }

    @Override
    public void recordRateLimitRejection() {
        rateLimitRejections.increment();
    }

    @Override
    public void recordRequestDuration(String mode, Duration duration) {
        Timer.builder("incidentiq.ingestion.request.duration")
                .tag("mode", mode)
                .register(meterRegistry)
                .record(duration);
    }

    @Override
    public void recordDatabaseDuration(String mode, Duration duration) {
        Timer.builder("incidentiq.ingestion.database.duration")
                .tag("mode", mode)
                .register(meterRegistry)
                .record(duration);
    }

    @Override
    public void recordBatchSize(int size) {
        batchSizeSummary.record(size);
    }

    @Override
    public void recordRetentionDeleted(long count) {
        if (count > 0) {
            retentionDeleted.increment(count);
        }
    }
}
