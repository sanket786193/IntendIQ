package com.incidentiq.demo.infrastructure.ratelimit;

import com.incidentiq.demo.application.port.out.DemoRateLimiterPort;
import com.incidentiq.demo.domain.model.DemoWorkspaceException;
import com.incidentiq.demo.domain.model.DemoWorkspaceException.Reason;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class InMemoryDemoRateLimiter implements DemoRateLimiterPort {

    private static final int MAX_ENTRIES = 10_000;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryDemoRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void checkSessionCreationAllowed(String clientKey, int maxPerHour) {
        checkLimit("create:" + clientKey, Math.max(1, maxPerHour), Duration.ofHours(1), "Demo session creation rate limit exceeded");
    }

    @Override
    public void checkSimulationAllowed(String sessionAndClientKey, int maxPerMinute) {
        checkLimit("sim:" + sessionAndClientKey, Math.max(1, maxPerMinute), Duration.ofMinutes(1), "Demo simulation rate limit exceeded");
    }

    private void checkLimit(String key, int limit, Duration window, String message) {
        Instant now = Instant.now(clock);
        if (counters.size() > MAX_ENTRIES) {
            counters.entrySet().removeIf(e -> !e.getValue().windowEnd().isAfter(now));
        }
        WindowCounter next = counters.compute(key, (k, cur) -> {
            if (cur == null || !cur.windowEnd().isAfter(now)) {
                return new WindowCounter(now.plus(window), 1);
            }
            return new WindowCounter(cur.windowEnd(), cur.count() + 1);
        });
        if (next.count() > limit) {
            long retryAfter = Math.max(1L, Duration.between(now, next.windowEnd()).toSeconds());
            throw new DemoWorkspaceException(message, Reason.RATE_LIMITED, retryAfter);
        }
    }

    private record WindowCounter(Instant windowEnd, int count) {
    }
}
