package com.incidentiq.detection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.detection.application.command.SimulateDetectionRuleCommand;
import com.incidentiq.detection.application.port.in.ProcessDetectedLogEventUseCase.ProcessingStatus;
import com.incidentiq.detection.application.port.out.DetectionCandidateRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionEventPublisherPort;
import com.incidentiq.detection.application.port.out.DetectionEvidenceRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionMetricsPort;
import com.incidentiq.detection.application.port.out.DetectionObservationRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionRuleRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionStateRepositoryPort;
import com.incidentiq.detection.application.registry.DetectionStrategyRegistry;
import com.incidentiq.detection.application.result.RuleSimulationResult;
import com.incidentiq.detection.application.usecase.DetectionEngineService;
import com.incidentiq.detection.application.usecase.DetectionManagementService;
import com.incidentiq.detection.application.usecase.DetectionRecoveryService;
import com.incidentiq.detection.domain.exception.DetectionSimulationLimitExceededException;
import com.incidentiq.detection.domain.model.DetectionCandidate;
import com.incidentiq.detection.domain.model.DetectionEventInput;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionState;
import com.incidentiq.detection.domain.model.DetectionStateStatus;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.DetectionWindow.EvidenceSnapshot;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import com.incidentiq.detection.infrastructure.config.DetectionConfigAdapter;
import com.incidentiq.detection.infrastructure.config.DetectionProperties;
import com.incidentiq.detection.infrastructure.metrics.MicrometerDetectionMetricsAdapter;
import com.incidentiq.detection.infrastructure.persistence.mapper.JacksonThresholdSnapshotCodec;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort.HistoricalLogSample;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class DetectionPipelineRecoveryAndSimulationTest {

    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID USER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    private Clock clock;
    private DetectionProperties properties;
    private DetectionConfigAdapter config;
    private ConsumerReceiptRepositoryPort receiptRepository;
    private DetectionRuleRepositoryPort ruleRepository;
    private DetectionObservationRepositoryPort observationRepository;
    private DetectionStateRepositoryPort stateRepository;
    private DetectionCandidateRepositoryPort candidateRepository;
    private DetectionEvidenceRepositoryPort evidenceRepository;
    private DetectionEventPublisherPort eventPublisher;
    private RecordResourceAuditUseCase auditUseCase;
    private SimpleMeterRegistry meterRegistry;
    private DetectionMetricsPort metrics;
    private DetectionEngineService engine;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(NOW, ZoneOffset.UTC);
        properties = new DetectionProperties();
        config = new DetectionConfigAdapter(properties);
        receiptRepository = mock(ConsumerReceiptRepositoryPort.class);
        ruleRepository = mock(DetectionRuleRepositoryPort.class);
        observationRepository = mock(DetectionObservationRepositoryPort.class);
        stateRepository = mock(DetectionStateRepositoryPort.class);
        candidateRepository = mock(DetectionCandidateRepositoryPort.class);
        evidenceRepository = mock(DetectionEvidenceRepositoryPort.class);
        eventPublisher = mock(DetectionEventPublisherPort.class);
        auditUseCase = mock(RecordResourceAuditUseCase.class);
        meterRegistry = new SimpleMeterRegistry();
        metrics = new MicrometerDetectionMetricsAdapter(meterRegistry, stateRepository, candidateRepository, clock);

        engine = new DetectionEngineService(
                receiptRepository, ruleRepository, observationRepository, stateRepository,
                candidateRepository, evidenceRepository, new DetectionStrategyRegistry(),
                eventPublisher, metrics, config, new JacksonThresholdSnapshotCodec(new ObjectMapper()),
                auditUseCase, clock
        );
    }

    @Test
    void createsCandidateOnThresholdUpdatesActiveEpisodeWithoutDuplicateEventAndHandlesDuplicatesAndLateEvents() {
        DetectionRule rule = errorCountRule(5);
        when(ruleRepository.findActiveByProjectId(PROJECT_ID)).thenReturn(List.of(rule));

        // 1. Excessively late event (> 60s + 2m) excluded cleanly
        when(receiptRepository.recordReceiptIfAbsent(any())).thenReturn(true);
        DetectionEventInput ancient = logEvent("ERROR", NOW.minusSeconds(600));
        assertThat(engine.process(ancient, "incidentiq.logs.ingested.v1", 0, 1L))
                .isEqualTo(ProcessingStatus.LATE_EXCLUDED);
        assertThat(meterRegistry.get("incidentiq.detection.events.late").counter().count()).isEqualTo(1.0);
        verify(observationRepository, never()).insertIfAbsent(any(), anyInt(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean(), anyBoolean(), anyBoolean(), any());

        // 2. Duplicate Kafka event skipped
        when(receiptRepository.recordReceiptIfAbsent(any())).thenReturn(false);
        assertThat(engine.process(logEvent("ERROR", NOW.minusSeconds(10)), "incidentiq.logs.ingested.v1", 0, 2L))
                .isEqualTo(ProcessingStatus.DUPLICATE);
        assertThat(meterRegistry.get("incidentiq.detection.events.duplicate").counter().count()).isEqualTo(1.0);

        // 3. Fifth error crosses threshold from IDLE -> creates 1 active episode + emits 1 event
        when(receiptRepository.recordReceiptIfAbsent(any())).thenReturn(true);
        DetectionState idleState = new DetectionState(
                UUID.randomUUID(), rule.id(), 1, PROJECT_ID, SERVICE_ID, "PRODUCTION", "fp",
                null, DetectionStateStatus.IDLE, NOW.minusSeconds(5), NOW.minusSeconds(5), null, null, 0L
        );
        when(stateRepository.lockOrCreate(any(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(idleState);
        when(observationRepository.insertIfAbsent(any(), anyInt(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean(), anyBoolean(), anyBoolean(), any()))
                .thenReturn(true);
        UUID log5Id = UUID.randomUUID();
        DetectionWindow window5 = new DetectionWindow(
                NOW.minusSeconds(60), NOW, 5, 5, 0, null,
                List.of(new EvidenceSnapshot(log5Id, "s-5", "ERROR_MATCH", "DB timeout", NOW))
        );
        when(observationRepository.aggregateWindow(any(), anyInt(), any(), any(), any(), anyInt()))
                .thenReturn(window5);

        DetectionEventInput fifth = logEvent("ERROR", NOW);
        assertThat(engine.process(fifth, "incidentiq.logs.ingested.v1", 0, 3L)).isEqualTo(ProcessingStatus.PROCESSED);
        verify(candidateRepository).insertActive(any());
        verify(eventPublisher).publishIncidentDetected(any());
        assertThat(meterRegistry.get("incidentiq.detection.candidates.created").counter().count()).isEqualTo(1.0);

        // 4. Sixth error hits ACTIVE episode -> updates existing candidate without second publish
        UUID epId = UUID.randomUUID();
        UUID candId = UUID.randomUUID();
        DetectionState activeState = new DetectionState(
                idleState.id(), rule.id(), 1, PROJECT_ID, SERVICE_ID, "PRODUCTION", "fp",
                epId, DetectionStateStatus.ACTIVE, NOW, NOW, NOW, null, 1L
        );
        when(stateRepository.lockOrCreate(any(), anyInt(), any(), any(), any(), any(), any())).thenReturn(activeState);
        when(candidateRepository.findActiveByEpisodeId(epId)).thenReturn(Optional.of(
                new DetectionCandidate(candId, epId, PROJECT_ID, SERVICE_ID, "PRODUCTION", rule.id(), 1,
                        RuleType.ERROR_COUNT, "fp", 1, IncidentSeverity.HIGH, "reason", 5, "{}",
                        NOW.minusSeconds(60), NOW, 5, NOW, NOW, null, null, EpisodeState.ACTIVE, 0L, List.of())
        ));
        engine.process(logEvent("ERROR", NOW), "incidentiq.logs.ingested.v1", 0, 4L);
        verify(candidateRepository).updateActiveObservation(eq(candId), any(), anyString(), any(Double.class), any(), any(), any());
        verify(eventPublisher, org.mockito.Mockito.times(1)).publishIncidentDetected(any());
        assertThat(meterRegistry.get("incidentiq.detection.candidates.updated").counter().count()).isEqualTo(1.0);
    }

    @Test
    void recoveryRequiresMeasuredHealthyActivityAndSustainedDuration() {
        DetectionRule rule = errorCountRule(5);
        UUID epId = UUID.randomUUID();
        UUID candId = UUID.randomUUID();
        DetectionState active = new DetectionState(
                UUID.randomUUID(), rule.id(), 1, PROJECT_ID, SERVICE_ID, "PRODUCTION", "fp",
                epId, DetectionStateStatus.ACTIVE, NOW.minusSeconds(120), NOW.minusSeconds(10), NOW.minusSeconds(120),
                NOW.minusSeconds(90), 0L
        );

        DetectionRecoveryService recoveryService = new DetectionRecoveryService(
                stateRepository, ruleRepository, observationRepository, candidateRepository,
                metrics, config, auditUseCase, clock
        );
        when(stateRepository.findActiveStates(200)).thenReturn(List.of(active));
        when(stateRepository.lockOrCreate(any(), anyInt(), any(), any(), any(), any(), any())).thenReturn(active);
        when(ruleRepository.findByIdAndProjectId(rule.id(), PROJECT_ID)).thenReturn(Optional.of(rule));
        when(observationRepository.aggregateWindow(any(), anyInt(), any(), any(), any(), anyInt()))
                .thenReturn(new DetectionWindow(NOW.minusSeconds(60), NOW, 10, 0, 0, null, List.of()));

        // Case 1: Silence (no recent traffic) MUST NOT recover
        when(observationRepository.hasRecentServiceActivity(any(), any(), any(), any(), any(), any())).thenReturn(false);
        assertThat(recoveryService.evaluateActiveRecoveries()).isZero();
        verify(candidateRepository, never()).markRecovered(any(), any(), any());

        // Case 2: Measured healthy traffic sustained >= 60s -> RECOVERED
        when(observationRepository.hasRecentServiceActivity(any(), any(), any(), any(), any(), any())).thenReturn(true);
        when(candidateRepository.findActiveByEpisodeId(epId)).thenReturn(Optional.of(
                new DetectionCandidate(candId, epId, PROJECT_ID, SERVICE_ID, "PRODUCTION", rule.id(), 1,
                        RuleType.ERROR_COUNT, "fp", 1, IncidentSeverity.HIGH, "reason", 5, "{}",
                        NOW.minusSeconds(180), NOW.minusSeconds(120), 5, NOW.minusSeconds(120), NOW.minusSeconds(120),
                        null, null, EpisodeState.ACTIVE, 0L, List.of())
        ));
        assertThat(recoveryService.evaluateActiveRecoveries()).isEqualTo(1);
        verify(candidateRepository).markRecovered(eq(candId), eq(NOW), anyString());
        assertThat(meterRegistry.get("incidentiq.detection.episodes.recovered").counter().count()).isEqualTo(1.0);
    }

    @Test
    void simulationEvaluatesHistoricalLogsWithoutMutatingLiveStateOrPublishingEvents() {
        ProjectAccessPort projectAccess = mock(ProjectAccessPort.class);
        ServiceDirectoryPort serviceDirectory = mock(ServiceDirectoryPort.class);
        LogHistoryQueryPort historyQuery = mock(LogHistoryQueryPort.class);

        DetectionManagementService management = new DetectionManagementService(
                projectAccess, serviceDirectory, historyQuery, ruleRepository, candidateRepository,
                evidenceRepository, new DetectionStrategyRegistry(), config, auditUseCase, clock
        );

        DetectionRule rule = errorCountRule(3);
        when(ruleRepository.findByIdAndProjectId(rule.id(), PROJECT_ID)).thenReturn(Optional.of(rule));

        assertThatThrownBy(() -> management.simulateRule(new SimulateDetectionRuleCommand(
                PROJECT_ID, rule.id(), USER_ID, NOW.minusSeconds(7200), NOW, 100
        ))).isInstanceOf(DetectionSimulationLimitExceededException.class);

        List<HistoricalLogSample> samples = List.of(
                sample("err1", NOW.minusSeconds(30)),
                sample("err2", NOW.minusSeconds(20)),
                sample("err3", NOW.minusSeconds(10))
        );
        when(historyQuery.findBoundedLogsForSimulation(eq(PROJECT_ID), any(), any(), any(), any(), anyInt()))
                .thenReturn(samples);

        RuleSimulationResult sim = management.simulateRule(new SimulateDetectionRuleCommand(
                PROJECT_ID, rule.id(), USER_ID, NOW.minusSeconds(60), NOW, 100
        ));

        assertThat(sim.eventsEvaluated()).isEqualTo(3);
        assertThat(sim.thresholdViolations()).isEqualTo(1);
        assertThat(sim.truncated()).isFalse();
        verify(candidateRepository, never()).insertActive(any());
        verify(eventPublisher, never()).publishIncidentDetected(any());
    }

    private DetectionRule errorCountRule(int threshold) {
        return new DetectionRule(
                UUID.randomUUID(), PROJECT_ID, null, "DB Errors", null, RuleType.ERROR_COUNT, RuleStatus.ACTIVE,
                "PRODUCTION", new RuleCondition(Set.of("ERROR", "FATAL"), Set.of(), Set.of(), List.of(), null, Set.of()),
                GroupingStrategy.ERROR_FINGERPRINT, ThresholdConfig.forErrorCount(threshold), 60, 1,
                IncidentSeverity.HIGH, 300, new RecoveryConfig(1.0, 60, 1), null, 1, USER_ID, NOW, NOW, 0L
        );
    }

    private DetectionEventInput logEvent(String level, Instant occurredAt) {
        UUID logId = UUID.randomUUID();
        return new DetectionEventInput(
                UUID.randomUUID(), logId, "src-" + logId, PROJECT_ID, SERVICE_ID, "PRODUCTION",
                level, "Database timeout for order 12345", "java.sql.SQLTimeoutException", "OrderRepo",
                null, null, null, null, null, "4bf92f3577b34da6a3ce929d0e0e4736", "corr-1", occurredAt
        );
    }

    private HistoricalLogSample sample(String msg, Instant occurredAt) {
        UUID id = UUID.randomUUID();
        return new HistoricalLogSample(
                id, "s-" + id, PROJECT_ID, SERVICE_ID, "PRODUCTION", "ERROR",
                "Database timeout for order 12345", "java.sql.SQLTimeoutException", "OrderRepo",
                null, null, null, null, null, null, null, occurredAt
        );
    }
}
