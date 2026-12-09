package com.incidentiq.dashboard.infrastructure.metrics;

import com.incidentiq.dashboard.application.port.out.DashboardMetricsPort;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class MicrometerDashboardMetricsAdapter implements DashboardMetricsPort {

    private final MeterRegistry registry;

    public MicrometerDashboardMetricsAdapter(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void recordDashboardQuery(String endpoint, Duration duration) {
        String tag = (endpoint == null || endpoint.isBlank()) ? "unknown" : endpoint;
        registry.counter("incidentiq.dashboard.queries.total", "endpoint", tag).increment();
        Timer.builder("incidentiq.dashboard.query.duration")
                .tag("endpoint", tag)
                .register(registry)
                .record(duration);
    }
}
