package com.incidentiq.detection.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.detection.application.port.in.EvaluateDetectionRecoveryUseCase;
import com.incidentiq.detection.application.port.out.DetectionCandidateRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionConfigPort;
import com.incidentiq.detection.application.port.out.DetectionMetricsPort;
import com.incidentiq.detection.application.port.out.DetectionObservationRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionRuleRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionStateRepositoryPort;
import com.incidentiq.detection.domain.algorithm.SlidingWindowAggregator;
import com.incidentiq.detection.domain.model.DetectionCandidate;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionState;
import com.incidentiq.detection.domain.model.DetectionStateStatus;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.event.DetectionEpisodeRecovered;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Evaluates active detection episodes for hysteresis-based recovery without
 * falsely treating silence or stopped log ingestion as healthy recovery.
 */
@Service
public class DetectionRecoveryService implements EvaluateDetectionRecoveryUseCase {

    private static final UUID SYSTEM_ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final DetectionStateRepositoryPort stateRepository;
    private final DetectionRuleRepositoryPort ruleRepository;
    private final DetectionObservationRepositoryPort observationRepository;
    private final DetectionCandidateRepositoryPort candidateRepository;
    private final DetectionMetricsPort metrics;
    private final DetectionConfigPort config;
    private final RecordResourceAuditUseCase resourceAuditUseCase;
    private final ApplicationEventPublisher domainEventPublisher;
    private final Clock clock;

    public DetectionRecoveryService(
            DetectionStateRepositoryPort stateRepository,
            DetectionRuleRepositoryPort ruleRepository,
            DetectionObservationRepositoryPort observationRepository,
            DetectionCandidateRepositoryPort candidateRepository,
            DetectionMetricsPort metrics,
            DetectionConfigPort config,
            RecordResourceAuditUseCase resourceAuditUseCase,
            Clock clock
    ) {
        this(
                stateRepository, ruleRepository, observationRepository, candidateRepository,
                metrics, config, resourceAuditUseCase, event -> {}, clock
        );
    }

    @Autowired
    public DetectionRecoveryService(
            DetectionStateRepositoryPort stateRepository,
            DetectionRuleRepositoryPort ruleRepository,
            DetectionObservationRepositoryPort observationRepository,
            DetectionCandidateRepositoryPort candidateRepository,
            DetectionMetricsPort metrics,
            DetectionConfigPort config,
            RecordResourceAuditUseCase resourceAuditUseCase,
            ApplicationEventPublisher domainEventPublisher,
            Clock clock
    ) {
        this.stateRepository = stateRepository;
        this.ruleRepository = ruleRepository;
        this.observationRepository = observationRepository;
        this.candidateRepository = candidateRepository;
        this.metrics = metrics;
        this.config = config;
        this.resourceAuditUseCase = resourceAuditUseCase;
        this.domainEventPublisher = domainEventPublisher != null ? domainEventPublisher : event -> {};
        this.clock = clock;
    }

    @Override
    @Transactional
    public int evaluateActiveRecoveries() {
        List<DetectionState> activeStates = stateRepository.findActiveStates(200);
        if (activeStates.isEmpty()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        int recoveredCount = 0;

        for (DetectionState unlocked : activeStates) {
            DetectionState state = stateRepository.lockOrCreate(
                    unlocked.ruleId(),
                    unlocked.ruleRevision(),
                    unlocked.projectId(),
                    unlocked.serviceId(),
                    unlocked.environment(),
                    unlocked.groupingFingerprint(),
                    now
            );
            if (state.currentState() != DetectionStateStatus.ACTIVE || state.activeEpisodeId() == null) {
                continue;
            }

            DetectionRule rule = ruleRepository.findByIdAndProjectId(state.ruleId(), state.projectId()).orElse(null);
            if (rule == null || rule.status() == RuleStatus.ARCHIVED) {
                continue;
            }

            Instant windowStart = SlidingWindowAggregator.windowStart(now, rule.windowSeconds());
            DetectionWindow window = observationRepository.aggregateWindow(
                    rule.id(), rule.revision(), state.groupingFingerprint(),
                    windowStart, now, config.maxEvidencePerCandidate()
            );

            boolean healthyAndObserved = isMeasuredHealthy(rule, state, window, windowStart, now);
            if (!healthyAndObserved) {
                if (state.recoveryCandidateSince() != null) {
                    stateRepository.update(new DetectionState(
                            state.id(), state.ruleId(), state.ruleRevision(), state.projectId(), state.serviceId(),
                            state.environment(), state.groupingFingerprint(), state.activeEpisodeId(),
                            DetectionStateStatus.ACTIVE, now, state.lastObservationAt(), state.lastEmittedAt(),
                            null, state.version()
                    ));
                }
                continue;
            }

            Instant candidateSince = state.recoveryCandidateSince() != null ? state.recoveryCandidateSince() : now;
            long sustainedSeconds = Duration.between(candidateSince, now).getSeconds();
            if (sustainedSeconds < rule.recoveryConfig().recoveryDurationSeconds()) {
                stateRepository.update(new DetectionState(
                        state.id(), state.ruleId(), state.ruleRevision(), state.projectId(), state.serviceId(),
                        state.environment(), state.groupingFingerprint(), state.activeEpisodeId(),
                        DetectionStateStatus.ACTIVE, now, state.lastObservationAt(), state.lastEmittedAt(),
                        candidateSince, state.version()
                ));
                continue;
            }

            DetectionCandidate active = candidateRepository.findActiveByEpisodeId(state.activeEpisodeId()).orElse(null);
            if (active != null) {
                String reason = String.format(
                        "Measured metric stayed at or below recovery threshold %.2f with active traffic for %ds",
                        rule.recoveryConfig().recoveryThreshold(),
                        rule.recoveryConfig().recoveryDurationSeconds()
                );
                candidateRepository.markRecovered(active.id(), now, reason);
                resourceAuditUseCase.record(
                        SYSTEM_ACTOR_ID,
                        state.projectId(),
                        state.serviceId(),
                        ResourceAuditAction.DETECTION_EPISODE_RECOVERED,
                        "DETECTION_CANDIDATE",
                        active.id(),
                        AuditOutcome.SUCCESS,
                        Map.of(
                                "ruleId", rule.id().toString(),
                                "episodeId", state.activeEpisodeId().toString(),
                                "recoveryReason", reason
                        )
                );
                domainEventPublisher.publishEvent(new DetectionEpisodeRecovered(
                        active.id(),
                        active.episodeId(),
                        rule.id(),
                        state.projectId(),
                        state.serviceId(),
                        state.environment(),
                        reason,
                        now
                ));
            }

            stateRepository.update(new DetectionState(
                    state.id(), state.ruleId(), state.ruleRevision(), state.projectId(), state.serviceId(),
                    state.environment(), state.groupingFingerprint(), null,
                    DetectionStateStatus.RECOVERED, now, state.lastObservationAt(), state.lastEmittedAt(),
                    null, state.version()
            ));
            metrics.recordEpisodeRecovered();
            recoveredCount++;
        }

        return recoveredCount;
    }

    private boolean isMeasuredHealthy(
            DetectionRule rule,
            DetectionState state,
            DetectionWindow window,
            Instant windowStart,
            Instant now
    ) {
        double recoveryThreshold = rule.recoveryConfig().recoveryThreshold();
        int minSamples = rule.recoveryConfig().minimumRecoverySamples();

        return switch (rule.ruleType()) {
            case ERROR_RATE -> {
                if (window.totalSamples() < minSamples || window.totalSamples() == 0) {
                    yield false; // Silence or insufficient traffic must NOT mark healthy
                }
                double ratePct = (window.matchingCount() * 100.0) / window.totalSamples();
                yield ratePct <= recoveryThreshold;
            }
            case LATENCY_THRESHOLD -> {
                if (window.totalSamples() < minSamples) {
                    yield false;
                }
                yield window.latencyViolationCount() <= recoveryThreshold;
            }
            case ERROR_COUNT, CRITICAL_EVENT -> {
                boolean hasTraffic = observationRepository.hasRecentServiceActivity(
                        rule.id(), state.projectId(), state.serviceId(), state.environment(), windowStart, now
                );
                if (!hasTraffic) {
                    yield false; // Ingestion silence != recovery
                }
                yield window.matchingCount() <= recoveryThreshold;
            }
        };
    }
}
