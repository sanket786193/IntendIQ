package com.incidentiq.analysis.infrastructure.config;

import com.incidentiq.analysis.application.port.out.IncidentContextPort;
import com.incidentiq.detection.application.port.in.DetectionQueryPort;
import com.incidentiq.incident.application.port.in.IncidentAiContextQueryPort;
import com.incidentiq.incident.application.result.IncidentAiContext;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class IncidentContextAdapter implements IncidentContextPort {

    private final IncidentAiContextQueryPort incidentAiContextQueryPort;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final DetectionQueryPort detectionQueryPort;
    private final LogHistoryQueryPort logHistoryQueryPort;

    public IncidentContextAdapter(
            IncidentAiContextQueryPort incidentAiContextQueryPort,
            ServiceDirectoryPort serviceDirectoryPort,
            DetectionQueryPort detectionQueryPort,
            LogHistoryQueryPort logHistoryQueryPort
    ) {
        this.incidentAiContextQueryPort = incidentAiContextQueryPort;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.detectionQueryPort = detectionQueryPort;
        this.logHistoryQueryPort = logHistoryQueryPort;
    }

    @Override
    public IncidentSnapshot loadIncidentSnapshot(UUID projectId, UUID incidentId) {
        IncidentAiContext ctx = incidentAiContextQueryPort.getAiContextForSystem(projectId, incidentId);
        DetectionSnapshot det = ctx.detection() == null ? null : new DetectionSnapshot(
                ctx.detection().candidateId(),
                ctx.detection().episodeId(),
                ctx.detection().ruleId(),
                ctx.detection().ruleType(),
                ctx.detection().fingerprint(),
                ctx.detection().detectionReason(),
                ctx.detection().observedValue(),
                ctx.detection().configuredThreshold(),
                ctx.detection().windowSeconds(),
                ctx.detection().recoveredAt(),
                ctx.detection().recoveryReason()
        );
        List<AttachedEvidence> evidence = ctx.observedEvidence().stream()
                .map(e -> new AttachedEvidence(
                        e.evidenceId(), e.evidenceType().name(), e.sourceResourceId(),
                        e.sanitizedSummary(), e.sourceTimestamp()
                ))
                .toList();
        List<TimelineEntry> timeline = ctx.timeline().stream()
                .map(t -> new TimelineEntry(t.entryId(), t.eventType().name(), t.summary(), t.occurredAt()))
                .toList();
        List<HumanNote> notes = ctx.humanNotes().stream()
                .map(n -> new HumanNote(n.commentId(), n.commentType(), n.sanitizedContent(), n.createdAt()))
                .toList();
        List<ResolutionSnapshot> resolutions = ctx.historicalResolutions().stream()
                .map(r -> new ResolutionSnapshot(
                        r.resolutionId(), r.summary(), r.rootCause(),
                        r.rootCauseStatus() != null ? r.rootCauseStatus().name() : null,
                        r.remediationActions(), r.resolvedAt()
                ))
                .toList();

        return new IncidentSnapshot(
                ctx.incidentId(),
                ctx.reference(),
                ctx.projectId(),
                ctx.serviceId(),
                ctx.serviceName(),
                ctx.environment(),
                ctx.title(),
                ctx.description(),
                ctx.source().name(),
                ctx.status().name(),
                ctx.severity().name(),
                ctx.originalSeverity().name(),
                ctx.firstObservedAt(),
                ctx.createdAt(),
                ctx.acknowledgedAt(),
                ctx.mitigatedAt(),
                ctx.resolvedAt(),
                det,
                ctx.humanInvestigationSummary(),
                ctx.humanSuspectedCause(),
                evidence,
                timeline,
                notes,
                resolutions
        );
    }

    @Override
    public Optional<ServiceSnapshot> loadServiceSnapshot(UUID projectId, UUID serviceId) {
        return serviceDirectoryPort.findServiceMetadata(projectId, serviceId)
                .map(s -> new ServiceSnapshot(
                        s.id(), s.name(), s.environment(), s.technologyStack(), s.serviceVersion(), s.status()
                ));
    }

    @Override
    public Optional<DetectionRuleSnapshot> loadDetectionRule(UUID projectId, UUID ruleId) {
        return detectionQueryPort.findRuleSummary(projectId, ruleId)
                .map(r -> new DetectionRuleSnapshot(
                        r.ruleId(), r.name(), r.description(), r.ruleType(),
                        r.windowSeconds(), r.severity(), r.revision()
                ));
    }

    @Override
    public List<LogSample> loadRelevantLogs(
            UUID projectId, UUID serviceId, String environment, Instant startTime, Instant endTime,
            String traceId, String levelFilter, String keyword, int maxEvents
    ) {
        return logHistoryQueryPort.findRecentRelevantLogsForAnalysis(
                        projectId, serviceId, environment, startTime, endTime, traceId, levelFilter, keyword, maxEvents
                ).stream()
                .map(s -> new LogSample(
                        s.logId(), s.level(), s.message(), s.exceptionType(), s.topStackFrame(),
                        s.eventCategory(), s.httpStatus(), s.durationMs(), s.traceId(), s.correlationId(), s.occurredAt()
                ))
                .toList();
    }

    @Override
    public List<LogSample> loadLogsByIds(UUID projectId, List<UUID> logIds) {
        return logHistoryQueryPort.findSanitizedLogsByIds(projectId, logIds).stream()
                .map(s -> new LogSample(
                        s.logId(), s.level(), s.message(), s.exceptionType(), null,
                        null, null, null, s.traceId(), s.correlationId(), s.occurredAt()
                ))
                .toList();
    }
}
