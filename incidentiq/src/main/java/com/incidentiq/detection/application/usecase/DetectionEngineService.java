package com.incidentiq.detection.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.detection.application.port.in.ProcessDetectedLogEventUseCase;
import com.incidentiq.detection.application.port.out.DetectionCandidateRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionConfigPort;
import com.incidentiq.detection.application.port.out.DetectionEventPublisherPort;
import com.incidentiq.detection.application.port.out.DetectionEvidenceRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionMetricsPort;
import com.incidentiq.detection.application.port.out.DetectionObservationRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionRuleRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionStateRepositoryPort;
import com.incidentiq.detection.application.port.out.ThresholdSnapshotCodecPort;
import com.incidentiq.detection.application.registry.DetectionStrategyRegistry;
import com.incidentiq.detection.domain.algorithm.ErrorFingerprintGenerator;
import com.incidentiq.detection.domain.algorithm.SlidingWindowAggregator;
import com.incidentiq.detection.domain.event.DetectionEpisodeCreated;
import com.incidentiq.detection.domain.model.DetectionCandidate;
import com.incidentiq.detection.domain.model.DetectionEventInput;
import com.incidentiq.detection.domain.model.DetectionEvidence;
import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionState;
import com.incidentiq.detection.domain.model.DetectionStateStatus;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.DetectionWindow.EvidenceSnapshot;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentFingerprint;
import com.incidentiq.detection.domain.service.ObservationClassifier;
import com.incidentiq.detection.domain.service.ObservationClassifier.ClassifiedObservation;
import com.incidentiq.detection.domain.service.ObservationClassifier.ObservationKind;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Core transactional incident detection pipeline executed for each consumed
 * {@code LOG_INGESTED} event. Atomically claims the Kafka consumer receipt,
 * updates bounded sliding-window observations, locks/updates persistent detection state,
 * creates or updates deduplicated active episodes + bounded evidence, and enqueues
 * {@code INCIDENT_DETECTED} outbox events.
 */
@Service
public class DetectionEngineService implements ProcessDetectedLogEventUseCase {

    private static final Logger log = LoggerFactory.getLogger(DetectionEngineService.class);
    private static final UUID SYSTEM_ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final DetectionRuleRepositoryPort ruleRepository;
    private final DetectionObservationRepositoryPort observationRepository;
    private final DetectionStateRepositoryPort stateRepository;
    private final DetectionCandidateRepositoryPort candidateRepository;
    private final DetectionEvidenceRepositoryPort evidenceRepository;
    private final DetectionStrategyRegistry strategyRegistry;
    private final DetectionEventPublisherPort eventPublisher;
    private final DetectionMetricsPort metrics;
    private final DetectionConfigPort config;
    private final ThresholdSnapshotCodecPort thresholdCodec;
    private final RecordResourceAuditUseCase resourceAuditUseCase;
    private final Clock clock;
    private final ErrorFingerprintGenerator fingerprintGenerator = new ErrorFingerprintGenerator();

    public DetectionEngineService(
            ConsumerReceiptRepositoryPort receiptRepository,
            DetectionRuleRepositoryPort ruleRepository,
            DetectionObservationRepositoryPort observationRepository,
            DetectionStateRepositoryPort stateRepository,
            DetectionCandidateRepositoryPort candidateRepository,
            DetectionEvidenceRepositoryPort evidenceRepository,
            DetectionStrategyRegistry strategyRegistry,
            DetectionEventPublisherPort eventPublisher,
            DetectionMetricsPort metrics,
            DetectionConfigPort config,
            ThresholdSnapshotCodecPort thresholdCodec,
            RecordResourceAuditUseCase resourceAuditUseCase,
            Clock clock
    ) {
        this.receiptRepository = receiptRepository;
        this.ruleRepository = ruleRepository;
        this.observationRepository = observationRepository;
        this.stateRepository = stateRepository;
        this.candidateRepository = candidateRepository;
        this.evidenceRepository = evidenceRepository;
        this.strategyRegistry = strategyRegistry;
        this.eventPublisher = eventPublisher;
        this.metrics = metrics;
        this.config = config;
        this.thresholdCodec = thresholdCodec;
        this.resourceAuditUseCase = resourceAuditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ProcessingStatus process(DetectionEventInput event, String topic, int partition, long offset) {
        long startNanos = System.nanoTime();
        metrics.recordEventReceived();
        try {
            Instant now = Instant.now(clock);
            if (event.kafkaEventId() != null) {
                boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                        config.consumerGroupId(),
                        event.kafkaEventId(),
                        topic,
                        partition,
                        offset,
                        now
                ));
                if (!claimed) {
                    metrics.recordEventDuplicate();
                    log.debug("Duplicate Kafka event skipped by detection consumer: eventId={}", event.kafkaEventId());
                    return ProcessingStatus.DUPLICATE;
                }
            }

            List<DetectionRule> applicableRules = ruleRepository.findActiveByProjectId(event.projectId())
                    .stream()
                    .filter(rule -> rule.isApplicableTo(event))
                    .sorted(Comparator.comparing(DetectionRule::id)) // deterministic lock ordering
                    .toList();

            if (applicableRules.isEmpty()) {
                metrics.recordEventProcessed();
                return ProcessingStatus.PROCESSED;
            }

            int evaluatedAnyRule = 0;
            int lateRules = 0;
            Duration allowedLateness = config.allowedLateness();

            for (DetectionRule rule : applicableRules) {
                Instant latenessCutoff = now.minusSeconds(rule.windowSeconds()).minus(allowedLateness);
                if (event.occurredAt().isBefore(latenessCutoff)) {
                    lateRules++;
                    continue;
                }

                ClassifiedObservation classified = ObservationClassifier.classify(rule, event);
                if (classified.kind() == ObservationKind.IGNORED) {
                    continue;
                }

                if (classified.kind() == ObservationKind.SERVICE_HEARTBEAT) {
                    observationRepository.insertIfAbsent(
                            rule.id(),
                            rule.revision(),
                            ObservationClassifier.HEARTBEAT_GROUP_KEY,
                            classified.dedupKey(),
                            event.projectId(),
                            event.serviceId(),
                            event.environment(),
                            event.logId(),
                            event.sourceEventId() != null ? event.sourceEventId() : event.logId().toString(),
                            "Service heartbeat",
                            event.occurredAt(),
                            true,
                            false,
                            false,
                            null
                    );
                    evaluatedAnyRule++;
                    continue;
                }

                evaluatedAnyRule++;
                evaluateMatchingOrSampleObservation(rule, event, classified, now);
            }

            if (evaluatedAnyRule == 0 && lateRules > 0) {
                metrics.recordEventLate();
                return ProcessingStatus.LATE_EXCLUDED;
            }
            if (lateRules > 0) {
                metrics.recordEventLate();
            }
            metrics.recordEventProcessed();
            return ProcessingStatus.PROCESSED;
        } catch (RuntimeException ex) {
            metrics.recordProcessingFailure();
            throw ex;
        } finally {
            metrics.recordProcessingDuration(Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    private void evaluateMatchingOrSampleObservation(
            DetectionRule rule,
            DetectionEventInput event,
            ClassifiedObservation classified,
            Instant now
    ) {
        IncidentFingerprint fingerprint = fingerprintGenerator.resolveGroupingFingerprint(rule, event);
        String groupKey = fingerprint.value();

        // Bound active grouping cardinality per rule revision
        boolean existingGroup = stateRepository.existsGroup(
                event.projectId(), event.serviceId(), event.environment(), rule.id(), rule.revision(), groupKey
        );
        if (!existingGroup && stateRepository.countActiveGroupsForRule(rule.id(), rule.revision()) >= config.maxActiveGroupsPerRule()) {
            log.warn("Active grouping cardinality cap ({}) reached for ruleId={} revision={}; skipping new group",
                    config.maxActiveGroupsPerRule(), rule.id(), rule.revision());
            metrics.recordCandidateSuppressed();
            return;
        }

        // Acquire PostgreSQL FOR UPDATE row lock on state first to serialize concurrent episodes cleanly
        DetectionState state = stateRepository.lockOrCreate(
                rule.id(), rule.revision(), event.projectId(), event.serviceId(), event.environment(), groupKey, now
        );

        boolean insertedObservation = observationRepository.insertIfAbsent(
                rule.id(),
                rule.revision(),
                groupKey,
                classified.dedupKey(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.logId(),
                event.sourceEventId() != null ? event.sourceEventId() : event.logId().toString(),
                event.sanitizedSummary(),
                event.occurredAt(),
                classified.isSample(),
                classified.isError(),
                classified.isLatencyViolation(),
                classified.durationMs()
        );

        Instant windowEnd = (state.lastObservationAt() != null && state.lastObservationAt().isAfter(event.occurredAt()))
                ? state.lastObservationAt()
                : event.occurredAt();
        Instant windowStart = SlidingWindowAggregator.windowStart(windowEnd, rule.windowSeconds());

        if (rule.isSuppressedAt(now)) {
            metrics.recordCandidateSuppressed();
            stateRepository.update(new DetectionState(
                    state.id(), state.ruleId(), state.ruleRevision(), state.projectId(), state.serviceId(),
                    state.environment(), state.groupingFingerprint(), state.activeEpisodeId(), state.currentState(),
                    now, windowEnd, state.lastEmittedAt(), state.recoveryCandidateSince(), state.version()
            ));
            return;
        }

        long evalStart = System.nanoTime();
        DetectionWindow window = observationRepository.aggregateWindow(
                rule.id(), rule.revision(), groupKey, windowStart, windowEnd, config.maxEvidencePerCandidate()
        );
        DetectionResult result = strategyRegistry.resolve(rule.ruleType()).evaluate(rule, window, now);
        metrics.recordRuleEvaluated();
        metrics.recordRuleEvaluationDuration(Duration.ofNanos(System.nanoTime() - evalStart));

        if (!result.triggered()) {
            // Do not mark recovered instantaneously on a single observation; clear or keep recovery candidate
            stateRepository.update(new DetectionState(
                    state.id(), state.ruleId(), state.ruleRevision(), state.projectId(), state.serviceId(),
                    state.environment(), state.groupingFingerprint(), state.activeEpisodeId(), state.currentState(),
                    now, windowEnd, state.lastEmittedAt(),
                    state.currentState() == DetectionStateStatus.ACTIVE ? state.recoveryCandidateSince() : null,
                    state.version()
            ));
            return;
        }

        metrics.recordRuleTriggered();

        if (state.currentState() == DetectionStateStatus.ACTIVE && state.activeEpisodeId() != null) {
            DetectionCandidate active = candidateRepository.findActiveByEpisodeId(state.activeEpisodeId())
                    .orElse(null);
            if (active != null) {
                if (insertedObservation && classified.kind() == ObservationKind.MATCHING_EVENT) {
                    candidateRepository.updateActiveObservation(
                            active.id(),
                            result.severity(),
                            result.reason(),
                            result.observedValue(),
                            window.windowStart(),
                            window.windowEnd(),
                            windowEnd
                    );
                    persistBoundedEvidence(active.id(), classified.evidenceType(), event, now);
                    metrics.recordCandidateUpdated();
                }
                stateRepository.update(new DetectionState(
                        state.id(), state.ruleId(), state.ruleRevision(), state.projectId(), state.serviceId(),
                        state.environment(), state.groupingFingerprint(), state.activeEpisodeId(),
                        DetectionStateStatus.ACTIVE, now, windowEnd, state.lastEmittedAt(), null, state.version()
                ));
                return;
            }
        }

        // Create a brand new active detection episode
        UUID episodeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        List<EvidenceSnapshot> snapshots = result.evidenceReferences();

        DetectionCandidate newCandidate = new DetectionCandidate(
                candidateId,
                episodeId,
                event.projectId(),
                event.serviceId(),
                event.environment(),
                rule.id(),
                rule.revision(),
                rule.ruleType(),
                groupKey,
                fingerprint.version(),
                result.severity(),
                result.reason(),
                result.observedValue(),
                thresholdCodec.serializeThresholdSnapshot(rule.thresholdConfig()),
                window.windowStart(),
                window.windowEnd(),
                Math.max(1L, result.matchingEventCount()),
                now,
                windowEnd,
                null,
                null,
                EpisodeState.ACTIVE,
                0L,
                snapshots
        );
        candidateRepository.insertActive(newCandidate);
        persistWindowEvidence(candidateId, classified.evidenceType(), snapshots, event, now);
        metrics.recordCandidateCreated();

        boolean inCooldown = state.isInCooldown(now, rule.cooldownSeconds());
        Instant emittedAt = state.lastEmittedAt();
        if (inCooldown) {
            metrics.recordCandidateSuppressed();
        } else {
            emittedAt = now;
            List<UUID> evidenceLogIds = new ArrayList<>();
            for (EvidenceSnapshot snap : snapshots) {
                if (evidenceLogIds.size() >= config.maxEvidencePerCandidate()) {
                    break;
                }
                evidenceLogIds.add(snap.sourceLogId());
            }
            if (evidenceLogIds.isEmpty()) {
                evidenceLogIds.add(event.logId());
            }
            eventPublisher.publishIncidentDetected(new DetectionEpisodeCreated(
                    candidateId,
                    episodeId,
                    rule.id(),
                    rule.revision(),
                    event.projectId(),
                    event.serviceId(),
                    event.environment(),
                    groupKey,
                    result.severity().name(),
                    rule.ruleType().name(),
                    result.observedValue(),
                    result.configuredThreshold(),
                    rule.windowSeconds(),
                    evidenceLogIds,
                    event.correlationId(),
                    event.traceId(),
                    now
            ));
        }

        stateRepository.update(new DetectionState(
                state.id(), state.ruleId(), state.ruleRevision(), state.projectId(), state.serviceId(),
                state.environment(), state.groupingFingerprint(), episodeId,
                DetectionStateStatus.ACTIVE, now, windowEnd, emittedAt, null, state.version()
        ));

        resourceAuditUseCase.record(
                SYSTEM_ACTOR_ID,
                event.projectId(),
                event.serviceId(),
                ResourceAuditAction.DETECTION_EPISODE_CREATED,
                "DETECTION_CANDIDATE",
                candidateId,
                AuditOutcome.SUCCESS,
                Map.of(
                        "ruleId", rule.id().toString(),
                        "ruleRevision", rule.revision(),
                        "ruleType", rule.ruleType().name(),
                        "severity", result.severity().name(),
                        "fingerprint", groupKey,
                        "cooldownSuppressed", inCooldown
                )
        );
    }

    private void persistWindowEvidence(
            UUID candidateId,
            String evidenceType,
            List<EvidenceSnapshot> snapshots,
            DetectionEventInput currentEvent,
            Instant now
    ) {
        if (snapshots.isEmpty()) {
            persistBoundedEvidence(candidateId, evidenceType, currentEvent, now);
            return;
        }
        for (EvidenceSnapshot s : snapshots) {
            evidenceRepository.insertBoundedIfAbsent(
                    new DetectionEvidence(
                            UUID.randomUUID(),
                            candidateId,
                            s.sourceLogId(),
                            s.sourceEventId(),
                            s.evidenceType() != null ? s.evidenceType() : evidenceType,
                            s.sanitizedSummary(),
                            s.occurredAt(),
                            now
                    ),
                    config.maxEvidencePerCandidate()
            );
        }
    }

    private void persistBoundedEvidence(
            UUID candidateId,
            String evidenceType,
            DetectionEventInput event,
            Instant now
    ) {
        evidenceRepository.insertBoundedIfAbsent(
                new DetectionEvidence(
                        UUID.randomUUID(),
                        candidateId,
                        event.logId(),
                        event.sourceEventId() != null ? event.sourceEventId() : event.logId().toString(),
                        evidenceType,
                        event.sanitizedSummary(),
                        event.occurredAt(),
                        now
                ),
                config.maxEvidencePerCandidate()
        );
    }
}
