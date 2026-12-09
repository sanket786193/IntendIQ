package com.incidentiq.incident.infrastructure.metrics;

import com.incidentiq.incident.application.port.out.IncidentMetricsPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

@Component
public class MicrometerIncidentMetricsAdapter implements IncidentMetricsPort {

    private final IncidentRepositoryPort incidentRepository;
    private final Clock clock;

    private final Counter createdAutomatic;
    private final Counter createdManual;
    private final Counter acknowledged;
    private final Counter assigned;
    private final Counter mitigated;
    private final Counter resolved;
    private final Counter reopened;
    private final Counter merged;
    private final Counter transitionFailures;
    private final Counter concurrencyConflicts;
    private final Timer processingDuration;
    private final Timer timeToAcknowledge;
    private final Timer timeToResolve;

    private final AtomicLong cachedActiveIncidents = new AtomicLong(0);
    private volatile long lastRefreshMs = 0L;

    public MicrometerIncidentMetricsAdapter(
            MeterRegistry meterRegistry,
            IncidentRepositoryPort incidentRepository,
            Clock clock
    ) {
        this.incidentRepository = incidentRepository;
        this.clock = clock;

        this.createdAutomatic = Counter.builder("incidentiq.incidents.created")
                .tag("source", "AUTOMATIC").register(meterRegistry);
        this.createdManual = Counter.builder("incidentiq.incidents.created")
                .tag("source", "MANUAL").register(meterRegistry);
        this.acknowledged = Counter.builder("incidentiq.incidents.acknowledged").register(meterRegistry);
        this.assigned = Counter.builder("incidentiq.incidents.assigned").register(meterRegistry);
        this.mitigated = Counter.builder("incidentiq.incidents.mitigated").register(meterRegistry);
        this.resolved = Counter.builder("incidentiq.incidents.resolved").register(meterRegistry);
        this.reopened = Counter.builder("incidentiq.incidents.reopened").register(meterRegistry);
        this.merged = Counter.builder("incidentiq.incidents.merged").register(meterRegistry);
        this.transitionFailures = Counter.builder("incidentiq.incidents.transition.failures").register(meterRegistry);
        this.concurrencyConflicts = Counter.builder("incidentiq.incidents.concurrency.conflicts").register(meterRegistry);
        this.processingDuration = Timer.builder("incidentiq.incidents.processing.duration").register(meterRegistry);
        this.timeToAcknowledge = Timer.builder("incidentiq.incidents.time.to.acknowledge").register(meterRegistry);
        this.timeToResolve = Timer.builder("incidentiq.incidents.time.to.resolve").register(meterRegistry);

        Gauge.builder("incidentiq.incidents.active", this, adapter -> {
            adapter.refreshGaugeIfStale();
            return adapter.cachedActiveIncidents.get();
        }).register(meterRegistry);
    }

    private void refreshGaugeIfStale() {
        long nowMs = clock.millis();
        if (nowMs - lastRefreshMs < 2_000L) {
            return;
        }
        try {
            cachedActiveIncidents.set(incidentRepository.countAllActiveIncidents());
            lastRefreshMs = nowMs;
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void recordCreated(String source) {
        if ("AUTOMATIC".equalsIgnoreCase(source)) {
            createdAutomatic.increment();
        } else {
            createdManual.increment();
        }
    }

    @Override
    public void recordAcknowledged(Duration tta) {
        acknowledged.increment();
        if (tta != null && !tta.isNegative()) {
            timeToAcknowledge.record(tta);
        }
    }

    @Override public void recordAssigned() { assigned.increment(); }
    @Override public void recordMitigated() { mitigated.increment(); }

    @Override
    public void recordResolved(Duration ttr) {
        resolved.increment();
        if (ttr != null && !ttr.isNegative()) {
            timeToResolve.record(ttr);
        }
    }

    @Override public void recordReopened() { reopened.increment(); }
    @Override public void recordMerged() { merged.increment(); }
    @Override public void recordTransitionFailure() { transitionFailures.increment(); }
    @Override public void recordConcurrencyConflict() { concurrencyConflicts.increment(); }
    @Override public void recordProcessingDuration(Duration duration) {
        if (duration != null && !duration.isNegative()) {
            processingDuration.record(duration);
        }
    }
}
