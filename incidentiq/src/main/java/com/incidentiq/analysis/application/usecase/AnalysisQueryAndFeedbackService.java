package com.incidentiq.analysis.application.usecase;

import com.incidentiq.analysis.application.command.SubmitFeedbackCommand;
import com.incidentiq.analysis.application.port.in.AnalysisQueryAndFeedbackUseCase;
import com.incidentiq.analysis.application.port.in.IncidentToolQueryUseCase;
import com.incidentiq.analysis.application.port.out.AnalysisMetricsPort;
import com.incidentiq.analysis.application.port.out.IncidentContextPort;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.IncidentSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.LogSample;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort;
import com.incidentiq.analysis.domain.exception.AnalysisNotFoundException;
import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import com.incidentiq.analysis.domain.model.AnalysisFeedback;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.service.ContextSanitizer;
import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.domain.model.ProjectPermission;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalysisQueryAndFeedbackService implements AnalysisQueryAndFeedbackUseCase, IncidentToolQueryUseCase {

    private final InvestigationRepositoryPort repository;
    private final IncidentContextPort contextPort;
    private final ProjectAccessPort projectAccessPort;
    private final RecordResourceAuditUseCase auditUseCase;
    private final AnalysisMetricsPort metrics;
    private final Clock clock;

    public AnalysisQueryAndFeedbackService(
            InvestigationRepositoryPort repository,
            IncidentContextPort contextPort,
            ProjectAccessPort projectAccessPort,
            RecordResourceAuditUseCase auditUseCase,
            AnalysisMetricsPort metrics,
            Clock clock
    ) {
        this.repository = repository;
        this.contextPort = contextPort;
        this.projectAccessPort = projectAccessPort;
        this.auditUseCase = auditUseCase;
        this.metrics = metrics;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<InvestigationResult> listAnalyses(
            UUID projectId, UUID incidentId, UUID actingUserId, int page, int size
    ) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        contextPort.loadIncidentSnapshot(projectId, incidentId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        List<InvestigationResult> items = repository.findAnalysesByIncident(projectId, incidentId, safePage, safeSize);
        long total = repository.countAnalysesByIncident(projectId, incidentId);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public InvestigationResult getAnalysis(UUID projectId, UUID incidentId, UUID analysisId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        return repository.findAnalysisById(projectId, incidentId, analysisId)
                .orElseThrow(() -> new AnalysisNotFoundException("Incident analysis not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceReference> getAnalysisEvidence(UUID projectId, UUID incidentId, UUID analysisId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        InvestigationResult analysis = repository.findAnalysisById(projectId, incidentId, analysisId)
                .orElseThrow(() -> new AnalysisNotFoundException("Incident analysis not found"));
        return repository.findEvidenceByJobId(analysis.jobId());
    }

    @Override
    @Transactional
    public AnalysisFeedback submitFeedback(SubmitFeedbackCommand cmd) {
        projectAccessPort.requireAccess(cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_INCIDENTS);
        InvestigationResult analysis = repository.findAnalysisById(cmd.projectId(), cmd.incidentId(), cmd.analysisId())
                .orElseThrow(() -> new AnalysisNotFoundException("Incident analysis not found"));

        String cleanComments = ContextSanitizer.sanitizeAndBound(cmd.comments(), 2000);
        String cleanHypId = ContextSanitizer.sanitizeAndBound(cmd.rejectedHypothesisId(), 100);
        if (cleanHypId != null && !cleanHypId.isBlank()) {
            boolean matches = analysis.hypotheses().stream()
                    .anyMatch(h -> cleanHypId.equalsIgnoreCase(h.hypothesisId()));
            if (!matches) {
                throw new InvalidAnalysisInputException("rejectedHypothesisId does not exist in analysis");
            }
        }

        Instant now = Instant.now(clock);
        AnalysisFeedback feedback = repository.insertFeedback(new AnalysisFeedback(
                UUID.randomUUID(),
                analysis.id(),
                cmd.projectId(),
                cmd.actingUserId(),
                cmd.feedbackType(),
                cmd.rating(),
                cleanHypId,
                cleanComments,
                now,
                now
        ));

        auditUseCase.record(
                cmd.actingUserId(), cmd.projectId(), null,
                ResourceAuditAction.ANALYSIS_FEEDBACK_SUBMITTED, "ANALYSIS_FEEDBACK", feedback.id(),
                AuditOutcome.SUCCESS, Map.of(
                        "analysisId", analysis.id().toString(),
                        "feedbackType", cmd.feedbackType().name()
                )
        );
        metrics.recordFeedbackSubmitted(cmd.feedbackType().name());
        return feedback;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalysisFeedback> listFeedback(UUID projectId, UUID incidentId, UUID analysisId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        repository.findAnalysisById(projectId, incidentId, analysisId)
                .orElseThrow(() -> new AnalysisNotFoundException("Incident analysis not found"));
        return repository.findFeedbackByAnalysisId(projectId, analysisId);
    }

    // ---- Server-side scoped read-only LLM tool backend ----

    @Override
    @Transactional(readOnly = true)
    public String getIncidentDetails(UUID projectId, UUID incidentId) {
        IncidentSnapshot inc = contextPort.loadIncidentSnapshot(projectId, incidentId);
        return ContextSanitizer.sanitizeAndBound(
                "Reference=" + inc.reference() + ", Status=" + inc.status()
                        + ", Severity=" + inc.severity() + ", Environment=" + inc.environment()
                        + ", Title=" + inc.title()
                        + (inc.description() != null ? ", Description=" + inc.description() : ""),
                1200
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getIncidentEvidence(UUID projectId, UUID incidentId, int limit) {
        IncidentSnapshot inc = contextPort.loadIncidentSnapshot(projectId, incidentId);
        int bounded = Math.min(Math.max(1, limit), 20);
        return inc.attachedEvidence().stream()
                .limit(bounded)
                .map(e -> "[" + e.evidenceType() + "] " + e.sourceResourceId() + ": "
                        + ContextSanitizer.sanitizeAndBound(e.sanitizedSummary(), 300))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> searchIncidentLogs(
            UUID projectId, UUID incidentId, String level, String keyword, String traceId, int limit
    ) {
        IncidentSnapshot inc = contextPort.loadIncidentSnapshot(projectId, incidentId);
        Instant end = inc.createdAt() != null ? inc.createdAt().plusSeconds(120) : Instant.now(clock);
        Instant start = (inc.firstObservedAt() != null ? inc.firstObservedAt() : end).minusSeconds(600);
        int bounded = Math.min(Math.max(1, limit), 20);
        List<LogSample> logs = contextPort.loadRelevantLogs(
                projectId, inc.serviceId(), inc.environment(), start, end, traceId, level, keyword, bounded
        );
        return logs.stream()
                .map(l -> "[" + l.occurredAt() + "] [" + l.level() + "] "
                        + (l.exceptionType() != null ? l.exceptionType() + ": " : "")
                        + ContextSanitizer.sanitizeAndBound(l.message(), 300))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public String getDetectionRuleDetails(UUID projectId, UUID incidentId) {
        IncidentSnapshot inc = contextPort.loadIncidentSnapshot(projectId, incidentId);
        if (inc.detection() == null || inc.detection().ruleId() == null) {
            return "No automated detection rule associated with this incident.";
        }
        return contextPort.loadDetectionRule(projectId, inc.detection().ruleId())
                .map(r -> ContextSanitizer.sanitizeAndBound(
                        "Rule=" + r.name() + ", Type=" + r.ruleType() + ", Window=" + r.windowSeconds()
                                + "s, Severity=" + r.severity() + ", Rev=" + r.revision(),
                        600
                ))
                .orElse("Detection rule metadata unavailable.");
    }

    @Override
    @Transactional(readOnly = true)
    public String getServiceMetadata(UUID projectId, UUID incidentId) {
        IncidentSnapshot inc = contextPort.loadIncidentSnapshot(projectId, incidentId);
        return contextPort.loadServiceSnapshot(projectId, inc.serviceId())
                .map(s -> ContextSanitizer.sanitizeAndBound(
                        "Service=" + s.name() + ", Env=" + s.environment()
                                + ", TechStack=" + s.technologyStack() + ", Version=" + s.serviceVersion(),
                        600
                ))
                .orElse("Service=" + ContextSanitizer.sanitizeAndBound(inc.serviceName(), 150));
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getIncidentTimeline(UUID projectId, UUID incidentId, int limit) {
        IncidentSnapshot inc = contextPort.loadIncidentSnapshot(projectId, incidentId);
        int bounded = Math.min(Math.max(1, limit), 25);
        return inc.timeline().stream()
                .limit(bounded)
                .map(t -> "[" + t.occurredAt() + "] " + t.eventType() + ": "
                        + ContextSanitizer.sanitizeAndBound(t.summary(), 250))
                .toList();
    }
}
