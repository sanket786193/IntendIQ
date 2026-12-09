package com.incidentiq.incident;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.detection.application.port.in.DetectionQueryPort;
import com.incidentiq.incident.application.command.CreateManualIncidentCommand;
import com.incidentiq.incident.application.command.ResolveIncidentCommand;
import com.incidentiq.incident.application.command.SavePostmortemCommand;
import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase.PostmortemReportResult;
import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase.DetectedIncidentInput;
import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase.ProcessingOutcome;
import com.incidentiq.incident.application.port.out.IncidentCommentRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentConfigPort;
import com.incidentiq.incident.application.port.out.IncidentEventPublisherPort;
import com.incidentiq.incident.application.port.out.IncidentEvidenceRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentMetricsPort;
import com.incidentiq.incident.application.port.out.IncidentPostmortemRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentRelationshipRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort.SearchPageResult;
import com.incidentiq.incident.application.port.out.IncidentTimelineRepositoryPort;
import com.incidentiq.incident.application.query.ListIncidentsQuery;
import com.incidentiq.incident.application.result.IncidentAiContext;
import com.incidentiq.incident.application.result.IncidentPageResult;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.usecase.AutomaticIncidentCreationService;
import com.incidentiq.incident.application.usecase.IncidentCollaborationService;
import com.incidentiq.incident.application.usecase.IncidentCursorCodec;
import com.incidentiq.incident.application.usecase.IncidentLifecycleService;
import com.incidentiq.incident.application.usecase.IncidentSupportHelper;
import com.incidentiq.incident.domain.exception.IncidentEvidenceNotFoundException;
import com.incidentiq.incident.domain.exception.IncidentVersionConflictException;
import com.incidentiq.incident.domain.exception.InvalidIncidentAssignmentException;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.exception.InvalidIncidentMergeException;
import com.incidentiq.incident.domain.model.ActorType;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentAssignment;
import com.incidentiq.incident.domain.model.IncidentCommentType;
import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentId;
import com.incidentiq.incident.domain.model.IncidentPostmortem;
import com.incidentiq.incident.domain.model.IncidentRelationship;
import com.incidentiq.incident.domain.model.IncidentRelationshipType;
import com.incidentiq.incident.domain.model.IncidentResponseCycle;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import com.incidentiq.incident.domain.model.PostmortemStatus;
import com.incidentiq.incident.domain.model.ResolutionCategory;
import com.incidentiq.incident.domain.model.RootCauseStatus;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort.SanitizedEvidenceLog;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort.ServiceSummary;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IncidentUseCasesAndCollaborationTest {

    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final UUID RESPONDER_ID = UUID.randomUUID();
    private static final UUID VIEWER_ID = UUID.randomUUID();

    private ConsumerReceiptRepositoryPort receiptRepo;
    private IncidentRepositoryPort incidentRepo;
    private IncidentTimelineRepositoryPort timelineRepo;
    private IncidentCommentRepositoryPort commentRepo;
    private IncidentEvidenceRepositoryPort evidenceRepo;
    private IncidentPostmortemRepositoryPort postmortemRepo;
    private IncidentRelationshipRepositoryPort relationshipRepo;
    private IncidentEventPublisherPort eventPublisher;
    private IncidentMetricsPort metrics;
    private IncidentConfigPort config;
    private ProjectAccessPort projectAccessPort;
    private ServiceDirectoryPort serviceDirectoryPort;
    private UserLookupPort userLookupPort;
    private LogHistoryQueryPort logHistoryQueryPort;
    private DetectionQueryPort detectionQueryPort;
    private RecordResourceAuditUseCase auditUseCase;

    private AutomaticIncidentCreationService automaticService;
    private IncidentLifecycleService lifecycleService;
    private IncidentCollaborationService collaborationService;

    @BeforeEach
    void setUp() {
        receiptRepo = mock(ConsumerReceiptRepositoryPort.class);
        incidentRepo = mock(IncidentRepositoryPort.class);
        timelineRepo = mock(IncidentTimelineRepositoryPort.class);
        commentRepo = mock(IncidentCommentRepositoryPort.class);
        evidenceRepo = mock(IncidentEvidenceRepositoryPort.class);
        postmortemRepo = mock(IncidentPostmortemRepositoryPort.class);
        relationshipRepo = mock(IncidentRelationshipRepositoryPort.class);
        eventPublisher = mock(IncidentEventPublisherPort.class);
        metrics = mock(IncidentMetricsPort.class);
        projectAccessPort = mock(ProjectAccessPort.class);
        serviceDirectoryPort = mock(ServiceDirectoryPort.class);
        userLookupPort = mock(UserLookupPort.class);
        logHistoryQueryPort = mock(LogHistoryQueryPort.class);
        detectionQueryPort = mock(DetectionQueryPort.class);
        auditUseCase = mock(RecordResourceAuditUseCase.class);

        config = new IncidentConfigPort() {
            @Override public boolean isEnabled() { return true; }
            @Override public String consumerGroupId() { return "incidentiq-incident-management-v1"; }
            @Override public int consumerConcurrency() { return 1; }
            @Override public int maxTitleLength() { return 255; }
            @Override public int maxDescriptionLength() { return 10000; }
            @Override public int maxCommentLength() { return 5000; }
            @Override public int maxEvidencePerIncident() { return 100; }
            @Override public int maxPageSize() { return 200; }
            @Override public int defaultReportingPeriodDays() { return 30; }
            @Override public int maxReportingPeriodDays() { return 365; }
        };

        IncidentSupportHelper support = new IncidentSupportHelper(
                incidentRepo, timelineRepo, evidenceRepo, eventPublisher, metrics,
                serviceDirectoryPort, userLookupPort, auditUseCase
        );
        automaticService = new AutomaticIncidentCreationService(
                receiptRepo, incidentRepo, evidenceRepo, serviceDirectoryPort, detectionQueryPort,
                logHistoryQueryPort, config, metrics, support, FIXED_CLOCK
        );
        lifecycleService = new IncidentLifecycleService(
                projectAccessPort, serviceDirectoryPort, userLookupPort, logHistoryQueryPort,
                detectionQueryPort, incidentRepo, evidenceRepo, config, metrics, support, FIXED_CLOCK
        );
        collaborationService = new IncidentCollaborationService(
                projectAccessPort, serviceDirectoryPort, logHistoryQueryPort, detectionQueryPort,
                incidentRepo, timelineRepo, commentRepo, evidenceRepo, postmortemRepo,
                relationshipRepo, config, metrics, support, FIXED_CLOCK
        );
    }

    @Test
    void automaticCreationEnforcesKafkaReceiptAndEpisodeDeduplicationAndRecoveryDoesNotResolve() {
        UUID episodeId = UUID.randomUUID();
        UUID candId = UUID.randomUUID();
        UUID logId = UUID.randomUUID();
        DetectedIncidentInput input = new DetectedIncidentInput(
                UUID.randomUUID(), candId, episodeId, UUID.randomUUID(), 1, PROJECT_ID, SERVICE_ID,
                "PRODUCTION", "fp-db", "HIGH", "ERROR_COUNT", 6, 5, 60, List.of(logId), "corr-1", null, NOW
        );

        when(receiptRepo.recordReceiptIfAbsent(any())).thenReturn(true, false, true);
        when(serviceDirectoryPort.findServiceSummary(PROJECT_ID, SERVICE_ID))
                .thenReturn(Optional.of(new ServiceSummary(SERVICE_ID, PROJECT_ID, "Payment Service", "PRODUCTION", "ACTIVE")));
        when(incidentRepo.findByPrimaryEpisodeId(episodeId)).thenReturn(Optional.empty());
        when(incidentRepo.nextIncidentReference(PROJECT_ID)).thenReturn("INC-000001");
        when(incidentRepo.insertAutomaticIgnoringEpisodeConflict(any())).thenAnswer(inv -> inv.getArgument(0));
        when(logHistoryQueryPort.findSanitizedLogsByIds(eq(PROJECT_ID), any()))
                .thenReturn(List.of(new SanitizedEvidenceLog(logId, SERVICE_ID, "PRODUCTION", "ERROR",
                        "DB pool timeout password=[REDACTED]", "SQLTimeoutException", null, "corr-1", NOW.minusSeconds(5))));

        assertThat(automaticService.process(input, "incidentiq.incidents.detected.v1", 0, 1L))
                .isEqualTo(ProcessingOutcome.CREATED);
        verify(eventPublisher).publishLifecycleEvent(any());
        verify(metrics).recordCreated("AUTOMATIC");

        // Duplicate Kafka delivery is skipped at receipt check
        assertThat(automaticService.process(input, "incidentiq.incidents.detected.v1", 0, 1L))
                .isEqualTo(ProcessingOutcome.DUPLICATE_EVENT);

        // Concurrent/duplicate event with different kafkaEventId for same episode returns EXISTING_EPISODE
        DetectedIncidentInput sameEpisodeNewEvent = new DetectedIncidentInput(
                UUID.randomUUID(), candId, episodeId, input.ruleId(), 1, PROJECT_ID, SERVICE_ID,
                "PRODUCTION", "fp-db", "HIGH", "ERROR_COUNT", 7, 5, 60, List.of(), "corr-2", null, NOW
        );
        Incident activeIncident = Incident.createAutomatic(
                IncidentId.random(), PROJECT_ID, SERVICE_ID, "INC-000001", "Payment Service — Errors",
                "Timeout", IncidentSeverity.HIGH, "PRODUCTION", candId, episodeId, "fp-db",
                input.ruleId(), "ERROR_COUNT", 6, 5, 60, NOW.minusSeconds(30), NOW
        );
        when(incidentRepo.findByPrimaryEpisodeId(episodeId)).thenReturn(Optional.of(activeIncident));
        assertThat(automaticService.process(sameEpisodeNewEvent, "incidentiq.incidents.detected.v1", 0, 2L))
                .isEqualTo(ProcessingOutcome.EXISTING_EPISODE);

        // Detection recovery updates recovery indicator + timeline ONLY (status stays OPEN)
        when(incidentRepo.updateWithExpectedVersion(any(), anyLong())).thenAnswer(inv -> inv.getArgument(0));
        assertThat(automaticService.recordDetectionRecovery(PROJECT_ID, episodeId, "Error count dropped to 0", NOW.plusSeconds(120)))
                .isEqualTo(1);
        assertThat(activeIncident.getStatus()).isEqualTo(IncidentStatus.OPEN);
        assertThat(activeIncident.getDetectionRecoveredAt()).isEqualTo(NOW.plusSeconds(120));
    }

    @Test
    void enforcesManualIdempotencyAssignmentRbacConcurrencyAndResolutionReopenCycles() {
        when(projectAccessPort.requireAccess(PROJECT_ID, OWNER_ID, ProjectPermission.MANAGE_INCIDENTS))
                .thenReturn(new ProjectAccessContext(PROJECT_ID, ProjectStatus.ACTIVE, ProjectRole.OWNER));
        when(projectAccessPort.requireAccess(PROJECT_ID, OWNER_ID, ProjectPermission.ASSIGN_INCIDENTS))
                .thenReturn(new ProjectAccessContext(PROJECT_ID, ProjectStatus.ACTIVE, ProjectRole.OWNER));
        when(projectAccessPort.requireAccess(PROJECT_ID, RESPONDER_ID, ProjectPermission.ASSIGN_INCIDENTS))
                .thenThrow(new ProjectAccessDeniedException("Responder cannot assign others"));

        Incident existingManual = Incident.createManual(
                IncidentId.random(), PROJECT_ID, SERVICE_ID, "INC-000010", "Retry safe",
                "desc", IncidentSeverity.MEDIUM, "PRODUCTION", "idem-retry-1", NOW, OWNER_ID, NOW, 255, 10000
        );
        when(incidentRepo.findByManualIdempotencyKey(PROJECT_ID, "idem-retry-1"))
                .thenReturn(Optional.of(existingManual));
        when(serviceDirectoryPort.findServiceNamesByProjectId(PROJECT_ID, List.of(SERVICE_ID)))
                .thenReturn(Map.of(SERVICE_ID, "Order Service"));

        IncidentResult retried = lifecycleService.createManualIncident(new CreateManualIncidentCommand(
                PROJECT_ID, OWNER_ID, SERVICE_ID, "Retry safe", "desc", IncidentSeverity.MEDIUM, NOW, "idem-retry-1", List.of()
        ));
        assertThat(retried.reference()).isEqualTo("INC-000010");
        verify(incidentRepo, never()).insertNew(any());

        // Archived project rejects mutations
        UUID archivedProj = UUID.randomUUID();
        when(projectAccessPort.requireAccess(archivedProj, OWNER_ID, ProjectPermission.MANAGE_INCIDENTS))
                .thenReturn(new ProjectAccessContext(archivedProj, ProjectStatus.ARCHIVED, ProjectRole.OWNER));
        assertThatThrownBy(() -> lifecycleService.createManualIncident(new CreateManualIncidentCommand(
                archivedProj, OWNER_ID, SERVICE_ID, "Fail", "desc", IncidentSeverity.LOW, NOW, null, List.of()
        ))).isInstanceOf(ProjectArchivedException.class);

        // VIEWER cannot be assigned; RESPONDER cannot assign another responder
        when(userLookupPort.findIdentityById(UserId.of(VIEWER_ID)))
                .thenReturn(Optional.of(new UserIdentityView(VIEWER_ID, "Pat", "Viewer", "v@example.com", UserStatus.ACTIVE)));
        when(projectAccessPort.findMemberRole(PROJECT_ID, VIEWER_ID)).thenReturn(Optional.of(ProjectRole.VIEWER));
        assertThatThrownBy(() -> lifecycleService.assign(PROJECT_ID, existingManual.getId().value(), OWNER_ID, VIEWER_ID, "assign", null))
                .isInstanceOf(InvalidIncidentAssignmentException.class);
        assertThatThrownBy(() -> lifecycleService.assign(PROJECT_ID, existingManual.getId().value(), RESPONDER_ID, OWNER_ID, "assign", null))
                .isInstanceOf(ProjectAccessDeniedException.class);

        // Optimistic concurrency conflict caught cleanly
        when(incidentRepo.findByIdAndProjectId(existingManual.getId().value(), PROJECT_ID))
                .thenReturn(Optional.of(existingManual));
        assertThatThrownBy(() -> lifecycleService.acknowledge(PROJECT_ID, existingManual.getId().value(), OWNER_ID, 99L))
                .isInstanceOf(IncidentVersionConflictException.class);
        verify(metrics).recordConcurrencyConflict();

        // Resolve and reopen start cycle #2 while preserving cycle #1 + resolution
        when(incidentRepo.updateWithExpectedVersion(any(), eq(0L))).thenAnswer(inv -> inv.getArgument(0));
        when(incidentRepo.findCurrentResponseCycle(existingManual.getId().value()))
                .thenReturn(Optional.of(new IncidentResponseCycle(UUID.randomUUID(), existingManual.getId().value(), 1, NOW, NOW, null, null)));
        lifecycleService.resolve(new ResolveIncidentCommand(
                PROJECT_ID, existingManual.getId().value(), OWNER_ID, "Patched timeout", null,
                RootCauseStatus.UNKNOWN, ResolutionCategory.CONFIG_CHANGE, null, null, false, 0L
        ));
        verify(incidentRepo).insertResolution(any());
        verify(metrics).recordResolved(any());

        IncidentResult reopened = lifecycleService.reopen(PROJECT_ID, existingManual.getId().value(), OWNER_ID, "Issue returned", 0L);
        assertThat(reopened.status()).isEqualTo(IncidentStatus.OPEN);
        assertThat(reopened.reopenCount()).isEqualTo(1);
        verify(incidentRepo).insertResponseCycle(any());
    }

    @Test
    void enforcesEvidenceIsolationMergeValidationAndAiContextBoundary() {
        UUID incId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        Incident src = Incident.createManual(
                IncidentId.of(incId), PROJECT_ID, SERVICE_ID, "INC-000020", "Source inc",
                "desc", IncidentSeverity.HIGH, "PRODUCTION", null, NOW, OWNER_ID, NOW, 255, 10000
        );
        Incident targetStaging = Incident.createManual(
                IncidentId.of(targetId), PROJECT_ID, SERVICE_ID, "INC-000021", "Staging inc",
                "desc", IncidentSeverity.HIGH, "STAGING", null, NOW, OWNER_ID, NOW, 255, 10000
        );

        when(projectAccessPort.requireAccess(eq(PROJECT_ID), eq(OWNER_ID), any()))
                .thenReturn(new ProjectAccessContext(PROJECT_ID, ProjectStatus.ACTIVE, ProjectRole.OWNER));
        when(incidentRepo.findByIdAndProjectId(incId, PROJECT_ID)).thenReturn(Optional.of(src));

        // Cross-project log attachment denied with 404
        UUID otherProjectLog = UUID.randomUUID();
        when(logHistoryQueryPort.findSanitizedLog(PROJECT_ID, otherProjectLog)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> collaborationService.attachEvidence(
                PROJECT_ID, incId, OWNER_ID, IncidentEvidenceType.LOG_EVENT, otherProjectLog.toString(), null, null
        )).isInstanceOf(IncidentEvidenceNotFoundException.class);

        // Cross-environment merge rejected
        when(incidentRepo.findTwoLockedOrderedById(PROJECT_ID, incId, targetId)).thenReturn(List.of(src, targetStaging));
        assertThatThrownBy(() -> collaborationService.mergeIncidents(PROJECT_ID, incId, targetId, OWNER_ID, "Merge", 0L))
                .isInstanceOf(InvalidIncidentMergeException.class);

        // AI context separates observed facts from human hypotheses cleanly
        when(serviceDirectoryPort.findServiceNamesByProjectId(PROJECT_ID, List.of(SERVICE_ID)))
                .thenReturn(Map.of(SERVICE_ID, "Payment Service"));
        when(evidenceRepo.findByIncidentId(incId, 0, 100)).thenReturn(List.of());
        when(timelineRepo.findByIncidentIdPaged(incId, 0, 100)).thenReturn(List.of());
        when(commentRepo.findByIncidentId(incId, 0, 50)).thenReturn(List.of());
        when(relationshipRepo.findByIncidentId(incId)).thenReturn(List.of());
        when(incidentRepo.findResolutionsByIncidentId(incId)).thenReturn(List.of());

        IncidentAiContext ctx = collaborationService.getAiContext(PROJECT_ID, incId, OWNER_ID);
        assertThat(ctx.reference()).isEqualTo("INC-000020");
        assertThat(ctx.serviceName()).isEqualTo("Payment Service");
        assertThat(ctx.observedEvidence()).isEmpty();
    }

    @Test
    void validatesStatisticsReportingBoundsAndNullEmptySampleAverages() {
        when(projectAccessPort.requireAccess(PROJECT_ID, VIEWER_ID, ProjectPermission.VIEW_INCIDENTS))
                .thenReturn(new ProjectAccessContext(PROJECT_ID, ProjectStatus.ACTIVE, ProjectRole.VIEWER));

        // Invalid range rejected (from > to, or > maxReportingPeriodDays)
        assertThatThrownBy(() -> lifecycleService.getStatistics(PROJECT_ID, VIEWER_ID, NOW, NOW.minusSeconds(10)))
                .isInstanceOf(com.incidentiq.incident.domain.exception.InvalidIncidentInputException.class);
        assertThatThrownBy(() -> lifecycleService.getStatistics(
                PROJECT_ID, VIEWER_ID, NOW.minusSeconds(400L * 86400), NOW))
                .isInstanceOf(com.incidentiq.incident.domain.exception.InvalidIncidentInputException.class);

        // No qualifying samples return null averages rather than misleading zero
        var emptyStats = new com.incidentiq.incident.application.result.IncidentStatisticsResult(
                NOW.minusSeconds(30L * 86400), NOW, 0L, 0L, 0L, 0L, 0L, 0L,
                null, 0L, null, 0L, null, 0L, null, 0L, null,
                Map.of(), Map.of(), Map.of(),
                new com.incidentiq.incident.application.result.IncidentStatisticsResult.ResponseTimeDistribution(0, 0, 0, 0, 0, 0)
        );
        when(incidentRepo.computeStatistics(eq(PROJECT_ID), any(), any())).thenReturn(emptyStats);

        var stats = lifecycleService.getStatistics(PROJECT_ID, VIEWER_ID, null, null);
        assertThat(stats.meanTimeToDetectSeconds()).isNull();
        assertThat(stats.meanTimeToAcknowledgeSeconds()).isNull();
        assertThat(stats.meanTimeToResolveSeconds()).isNull();
        assertThat(stats.detectedSampleCount()).isZero();
    }

    @Test
    void usesBatchEvidenceCountsHandlesConcurrentManualIdempotencyAndEnrichesPostmortemReport() {
        when(projectAccessPort.requireAccess(eq(PROJECT_ID), eq(OWNER_ID), any()))
                .thenReturn(new ProjectAccessContext(PROJECT_ID, ProjectStatus.ACTIVE, ProjectRole.OWNER));

        // 1. Batch evidence count avoids N+1 in listIncidents + rejects invalid cursor sortBy
        Incident i1 = Incident.createManual(
                IncidentId.random(), PROJECT_ID, SERVICE_ID, "INC-000101", "First",
                "desc", IncidentSeverity.HIGH, "PRODUCTION", null, NOW, OWNER_ID, NOW, 255, 10000
        );
        Incident i2 = Incident.createManual(
                IncidentId.random(), PROJECT_ID, SERVICE_ID, "INC-000102", "Second",
                "desc", IncidentSeverity.LOW, "PRODUCTION", null, NOW, OWNER_ID, NOW, 255, 10000
        );
        when(incidentRepo.search(any(), any(), any())).thenReturn(new SearchPageResult(List.of(i1, i2), 2L, false));
        when(serviceDirectoryPort.findServiceNamesByProjectId(eq(PROJECT_ID), any()))
                .thenReturn(Map.of(SERVICE_ID, "Payment Service"));
        when(evidenceRepo.countByIncidentIds(List.of(i1.getId().value(), i2.getId().value())))
                .thenReturn(Map.of(i1.getId().value(), 4, i2.getId().value(), 1));

        IncidentPageResult page = lifecycleService.listIncidents(new ListIncidentsQuery(
                PROJECT_ID, OWNER_ID, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, "createdAt", "DESC", null, 0, 50
        ));
        assertThat(page.content()).hasSize(2);
        assertThat(page.content().get(0).evidenceCount()).isEqualTo(4);
        assertThat(page.content().get(1).evidenceCount()).isEqualTo(1);
        verify(evidenceRepo, never()).countByIncidentId(any());

        String cursor = IncidentCursorCodec.encode(NOW, i1.getId().value());
        assertThatThrownBy(() -> lifecycleService.listIncidents(new ListIncidentsQuery(
                PROJECT_ID, OWNER_ID, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, "severity", "DESC", cursor, 0, 50
        ))).isInstanceOf(InvalidIncidentInputException.class);

        // 2. Concurrent manual creation conflict on idempotencyKey returns winning incident cleanly
        when(serviceDirectoryPort.findServiceSummary(PROJECT_ID, SERVICE_ID))
                .thenReturn(Optional.of(new ServiceSummary(SERVICE_ID, PROJECT_ID, "Payment Service", "PRODUCTION", "ACTIVE")));
        when(incidentRepo.nextIncidentReference(PROJECT_ID)).thenReturn("INC-000103");
        when(incidentRepo.findByManualIdempotencyKey(PROJECT_ID, "race-key"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(i1));
        when(incidentRepo.insertManualIgnoringIdempotencyConflict(any())).thenReturn(null);
        when(evidenceRepo.countByIncidentId(i1.getId().value())).thenReturn(4);

        IncidentResult raceResult = lifecycleService.createManualIncident(new CreateManualIncidentCommand(
                PROJECT_ID, OWNER_ID, SERVICE_ID, "Concurrent retry", "desc", IncidentSeverity.HIGH, NOW, "race-key", List.of()
        ));
        assertThat(raceResult.reference()).isEqualTo("INC-000101");
        verify(incidentRepo, never()).insertResponseCycle(any());

        // 3. Postmortem includes incident reference, start/end timestamps, and factual timeline
        UUID incId = i1.getId().value();
        when(incidentRepo.findByIdAndProjectId(incId, PROJECT_ID)).thenReturn(Optional.of(i1));
        when(postmortemRepo.findByIncidentId(incId)).thenReturn(Optional.empty());
        when(postmortemRepo.saveNew(any())).thenAnswer(inv -> inv.getArgument(0));
        when(timelineRepo.findByIncidentIdPaged(incId, 0, 200)).thenReturn(List.of(
                new IncidentTimelineEntry(
                        UUID.randomUUID(), incId, IncidentTimelineEventType.INCIDENT_CREATED,
                        ActorType.USER, OWNER_ID, null, IncidentStatus.OPEN,
                        "Manual incident INC-000101 created", Map.of(), null, null, NOW, NOW
                )
        ));

        PostmortemReportResult savedPm = collaborationService.savePostmortem(new SavePostmortemCommand(
                PROJECT_ID, incId, OWNER_ID, "DB outage postmortem", "Checkout degraded",
                "Connection leak", null, null, null, null, "Enforce pool checks",
                List.of("Add Hikari alert"), null, null, PostmortemStatus.DRAFT, null
        ));
        assertThat(savedPm.incidentReference()).isEqualTo("INC-000101");
        assertThat(savedPm.incidentStartedAt()).isEqualTo(NOW);
        assertThat(savedPm.timeline()).hasSize(1);

        // 4. Assignments and relationships history retrieval
        when(incidentRepo.findAssignmentHistory(incId)).thenReturn(List.of(
                new IncidentAssignment(UUID.randomUUID(), incId, null, RESPONDER_ID, OWNER_ID, "Primary", NOW)
        ));
        when(relationshipRepo.findByIncidentId(incId)).thenReturn(List.of(
                new IncidentRelationship(incId, i2.getId().value(), IncidentRelationshipType.RELATED_TO, "Same DB", OWNER_ID, NOW)
        ));
        assertThat(collaborationService.listAssignments(PROJECT_ID, incId, OWNER_ID)).hasSize(1);
        assertThat(collaborationService.listRelationships(PROJECT_ID, incId, OWNER_ID)).hasSize(1);
    }
}
