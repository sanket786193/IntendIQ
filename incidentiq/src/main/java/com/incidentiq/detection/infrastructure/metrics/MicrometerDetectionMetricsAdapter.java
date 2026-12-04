package com.incidentiq.detection.infrastructure.metrics;

import com.incidentiq.detection.application.port.out.DetectionCandidateRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionMetricsPort;
import com.incidentiq.detection.application.port.out.DetectionStateRepositoryPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

@Component
public class MicrometerDetectionMetricsAdapter implements DetectionMetricsPort {

    private final DetectionStateRepositoryPort stateRepository;
    private final DetectionCandidateRepositoryPort candidateRepository;
    private final Clock clock;

    private final Counter eventsReceived;
    private final Counter eventsProcessed;
    private final Counter eventsDuplicate;
    private final Counter eventsLate;
    private final Counter eventsRejected;
    private final Counter rulesEvaluated;
    private final Counter rulesTriggered;
    private final Timer ruleEvaluationDuration;
    private final Counter candidatesCreated;
    private final Counter candidatesUpdated;
    private final Counter candidatesSuppressed;
    private final Counter episodesRecovered;
    private final Timer processingDuration;
    private final Counter processingFailures;

    private final AtomicLong cachedActiveGroups = new AtomicLong(0);
    private final AtomicLong cachedActiveEpisodes = new AtomicLong(0);
    private volatile long lastRefreshMs = 0L;

    public MicrometerDetectionMetricsAdapter(
            MeterRegistry meterRegistry,
            DetectionStateRepositoryPort stateRepository,
            DetectionCandidateRepositoryPort candidateRepository,
            Clock clock
    ) {
        this.stateRepository = stateRepository;
        this.candidateRepository = candidateRepository;
        this.clock = clock;

        this.eventsReceived = Counter.builder("incidentiq.detection.events.received").register(meterRegistry);
        this.eventsProcessed = Counter.builder("incidentiq.detection.events.processed").register(meterRegistry);
        this.eventsDuplicate = Counter.builder("incidentiq.detection.events.duplicate").register(meterRegistry);
        this.eventsLate = Counter.builder("incidentiq.detection.events.late").register(meterRegistry);
        this.eventsRejected = Counter.builder("incidentiq.detection.events.rejected").register(meterRegistry);
        this.rulesEvaluated = Counter.builder("incidentiq.detection.rules.evaluated").register(meterRegistry);
        this.rulesTriggered = Counter.builder("incidentiq.detection.rules.triggered").register(meterRegistry);
        this.ruleEvaluationDuration = Timer.builder("incidentiq.detection.rules.evaluation.duration").register(meterRegistry);
        this.candidatesCreated = Counter.builder("incidentiq.detection.candidates.created").register(meterRegistry);
        this.candidatesUpdated = Counter.builder("incidentiq.detection.candidates.updated").register(meterRegistry);
        this.candidatesSuppressed = Counter.builder("incidentiq.detection.candidates.suppressed").register(meterRegistry);
        this.episodesRecovered = Counter.builder("incidentiq.detection.episodes.recovered").register(meterRegistry);
        this.processingDuration = Timer.builder("incidentiq.detection.processing.duration").register(meterRegistry);
        this.processingFailures = Counter.builder("incidentiq.detection.processing.failures").register(meterRegistry);

        Gauge.builder("incidentiq.detection.active.groups", this, m -> {
            m.refreshGaugesIfStale();
            return m.cachedActiveGroups.get();
        }).register(meterRegistry);
        Gauge.builder("incidentiq.detection.active.episodes", this, m -> {
            m.refreshGaugesIfStale();
            return m.cachedActiveEpisodes.get();
        }).register(meterRegistry);
    }

    private void refreshGaugesIfStale() {
        long nowMs = clock.millis();
        if (nowMs - lastRefreshMs < 2_000L) {
            return;
        }
        try {
            cachedActiveGroups.set(stateRepository.countAllActiveStates());
            cachedActiveEpisodes.set(candidateRepository.countAllActiveEpisodes());
            lastRefreshMs = nowMs;
        } catch (RuntimeException ignored) {
        }
    }

    @Override public void recordEventReceived() { eventsReceived.increment(); }
    @Override public void recordEventProcessed() { eventsProcessed.increment(); }
    @Override public void recordEventDuplicate() { eventsDuplicate.increment(); }
    @Override public void recordEventLate() { eventsLate.increment(); }
    @Override public void recordEventRejected() { eventsRejected.increment(); }
    @Override public void recordRuleEvaluated() { rulesEvaluated.increment(); }
    @Override public void recordRuleTriggered() { rulesTriggered.increment(); }
    @Override public void recordRuleEvaluationDuration(Duration duration) { ruleEvaluationDuration.record(duration); }
    @Override public void recordCandidateCreated() { candidatesCreated.increment(); }
    @Override public void recordCandidateUpdated() { candidatesUpdated.increment(); }
    @Override public void recordCandidateSuppressed() { candidatesSuppressed.increment(); }
    @Override public void recordEpisodeRecovered() { episodesRecovered.increment(); }
    @Override public void recordProcessingDuration(Duration duration) { processingDuration.record(duration); }
    @Override public void recordProcessingFailure() { processingFailures.increment(); }
}
