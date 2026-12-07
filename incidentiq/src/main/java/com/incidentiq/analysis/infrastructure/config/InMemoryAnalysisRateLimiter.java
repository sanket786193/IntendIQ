package com.incidentiq.analysis.infrastructure.config;

import com.incidentiq.analysis.application.port.out.AnalysisRateLimiterPort;
import com.incidentiq.analysis.domain.exception.AnalysisBudgetExceededException;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class InMemoryAnalysisRateLimiter implements AnalysisRateLimiterPort {

    private final Clock clock;
    private final Map<UUID, WindowCounter> counters = new ConcurrentHashMap<>();

    public InMemoryAnalysisRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void checkAndConsumeManualRequestQuota(UUID projectId, int maxRequestsPerMinute) {
        Instant now = Instant.now(clock);
        long minuteBucket = now.getEpochSecond() / 60;
        WindowCounter counter = counters.compute(projectId, (k, existing) -> {
            if (existing == null || existing.bucket != minuteBucket) {
                return new WindowCounter(minuteBucket, 1);
            }
            return new WindowCounter(minuteBucket, existing.count + 1);
        });
        if (counter.count > maxRequestsPerMinute) {
            throw new AnalysisBudgetExceededException(
                    "Project AI investigation rate limit (" + maxRequestsPerMinute + "/min) exceeded"
            );
        }
    }

    private record WindowCounter(long bucket, int count) {
    }
}
