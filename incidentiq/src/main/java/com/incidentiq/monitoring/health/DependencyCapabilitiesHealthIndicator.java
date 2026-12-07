package com.incidentiq.monitoring.health;

import com.incidentiq.reliability.application.port.BackpressurePort;
import com.incidentiq.reliability.application.port.CircuitBreakerPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Exposes non-fatal capability degradation details (circuit breakers + backpressure snapshot)
 * for SRE diagnostics while keeping core health checks fast.
 */
@Component("capabilities")
public class DependencyCapabilitiesHealthIndicator implements HealthIndicator {

    private final ObjectProvider<CircuitBreakerPort> circuitBreakerProvider;
    private final ObjectProvider<BackpressurePort> backpressureProvider;

    public DependencyCapabilitiesHealthIndicator(
            ObjectProvider<CircuitBreakerPort> circuitBreakerProvider,
            ObjectProvider<BackpressurePort> backpressureProvider
    ) {
        this.circuitBreakerProvider = circuitBreakerProvider;
        this.backpressureProvider = backpressureProvider;
    }

    @Override
    public Health health() {
        Health.Builder builder = Health.up();
        CircuitBreakerPort cb = circuitBreakerProvider.getIfAvailable();
        if (cb != null) {
            builder.withDetail("circuitBreakers", cb.allStates());
        }
        BackpressurePort bp = backpressureProvider.getIfAvailable();
        if (bp != null) {
            BackpressurePort.Snapshot snap = bp.snapshot();
            builder.withDetail("backpressureLevel", snap.level().name());
            builder.withDetail("dbPoolUtilization", Math.round(snap.dbPoolUtilization() * 1000.0) / 10.0);
            builder.withDetail("outboxBacklog", snap.outboxBacklog());
            builder.withDetail("heapUtilization", Math.round(snap.heapUtilization() * 1000.0) / 10.0);
        }
        return builder.build();
    }
}
