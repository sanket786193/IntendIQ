package com.incidentiq.monitoring.metrics;

import com.incidentiq.reliability.domain.SloDefinitions;
import com.incidentiq.reliability.domain.SloDefinitions.ErrorBudgetSnapshot;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Low-cardinality SLI/SLO error budget tracker for core IncidentIQ availability objectives:
 * <ul>
 *   <li>{@code api_availability}: 99.9% non-5xx responses</li>
 *   <li>{@code ingestion_availability}: 99.95% synchronous log ingestion durability</li>
 *   <li>{@code detection_latency_sli}: 99.5% evaluations meeting target latency</li>
 * </ul>
 */
@Component
public class SloErrorBudgetMetrics {

    public static final String API_AVAILABILITY_SLO = "api_availability";
    public static final String INGESTION_AVAILABILITY_SLO = "ingestion_availability";
    public static final String DETECTION_LATENCY_SLO = "detection_latency_sli";

    private final Map<String, SloTracker> trackers = new ConcurrentHashMap<>();

    public SloErrorBudgetMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        registerSlo(registry, API_AVAILABILITY_SLO, 99.9);
        registerSlo(registry, INGESTION_AVAILABILITY_SLO, 99.95);
        registerSlo(registry, DETECTION_LATENCY_SLO, 99.5);
    }

    public void recordOutcome(String sloName, boolean failed) {
        SloTracker tracker = trackers.get(sloName);
        if (tracker == null) {
            return;
        }
        tracker.record(failed);
    }

    public ErrorBudgetSnapshot snapshot(String sloName) {
        SloTracker tracker = trackers.get(sloName);
        if (tracker == null) {
            throw new IllegalArgumentException("Unknown SLO: " + sloName);
        }
        return tracker.snapshot();
    }

    private void registerSlo(MeterRegistry registry, String sloName, double targetSuccessPercent) {
        SloTracker tracker = new SloTracker(sloName, targetSuccessPercent, registry);
        trackers.put(sloName, tracker);
        if (registry != null) {
            Gauge.builder("incidentiq.slo.error_budget.remaining_requests", tracker,
                            t -> t.snapshot().remainingErrorBudgetRequests())
                    .description("Remaining allowed failed requests under current SLO window")
                    .tag("slo", sloName)
                    .register(registry);
            Gauge.builder("incidentiq.slo.error_budget.burn_ratio", tracker,
                            t -> Double.isInfinite(t.snapshot().burnRatio()) ? 999.0 : t.snapshot().burnRatio())
                    .description("Error budget burn ratio (>1.0 indicates SLO exhaustion)")
                    .tag("slo", sloName)
                    .register(registry);
        }
    }

    private static final class SloTracker {
        private final String sloName;
        private final double targetSuccessPercent;
        private final AtomicLong eligible = new AtomicLong(0);
        private final AtomicLong failed = new AtomicLong(0);
        private final Counter eligibleCounter;
        private final Counter failedCounter;

        SloTracker(String sloName, double targetSuccessPercent, MeterRegistry registry) {
            this.sloName = sloName;
            this.targetSuccessPercent = targetSuccessPercent;
            if (registry != null) {
                this.eligibleCounter = registry.counter("incidentiq.slo.events.eligible", "slo", sloName);
                this.failedCounter = registry.counter("incidentiq.slo.events.failed", "slo", sloName);
            } else {
                this.eligibleCounter = null;
                this.failedCounter = null;
            }
        }

        void record(boolean isFailure) {
            eligible.incrementAndGet();
            if (eligibleCounter != null) {
                eligibleCounter.increment();
            }
            if (isFailure) {
                failed.incrementAndGet();
                if (failedCounter != null) {
                    failedCounter.increment();
                }
            }
        }

        ErrorBudgetSnapshot snapshot() {
            return SloDefinitions.calculateErrorBudget(
                    sloName, targetSuccessPercent, eligible.get(), failed.get());
        }
    }
}
