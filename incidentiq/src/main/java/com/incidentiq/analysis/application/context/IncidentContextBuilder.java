package com.incidentiq.analysis.application.context;

import com.incidentiq.analysis.application.context.ContextEvidenceSelector.SelectionResult;
import com.incidentiq.analysis.application.context.TokenBudgetManager.BudgetedSections;
import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.application.port.out.AnalysisMetricsPort;
import com.incidentiq.analysis.application.port.out.HistoricalContextPort;
import com.incidentiq.analysis.application.port.out.HistoricalContextPort.HistoricalKnowledgeResult;
import com.incidentiq.analysis.application.port.out.HistoricalContextPort.HistoricalRetrievalRequest;
import com.incidentiq.analysis.application.port.out.IncidentContextPort;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.IncidentSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.LogSample;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.ServiceSnapshot;
import com.incidentiq.analysis.domain.model.InvestigationContext;
import com.incidentiq.analysis.domain.model.InvestigationContext.DetectionSnapshot;
import com.incidentiq.analysis.domain.model.InvestigationContext.HistoricalResolutionFact;
import com.incidentiq.analysis.domain.model.InvestigationContext.HumanNote;
import com.incidentiq.analysis.domain.model.InvestigationContext.KnowledgeCitationFact;
import com.incidentiq.analysis.domain.model.InvestigationContext.TimelineFact;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.service.ContextSanitizer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Builds a bounded, sanitized, deterministic {@link InvestigationContext} prior to LLM invocation
 * without holding database write transactions open.
 */
@Component
public class IncidentContextBuilder {

    private final IncidentContextPort contextPort;
    private final ContextEvidenceSelector evidenceSelector;
    private final TokenBudgetManager budgetManager;
    private final AnalysisConfigPort config;
    private final AnalysisMetricsPort metrics;
    private final HistoricalContextPort historicalContextPort;
    private final Clock clock;

    public IncidentContextBuilder(
            IncidentContextPort contextPort,
            ContextEvidenceSelector evidenceSelector,
            TokenBudgetManager budgetManager,
            AnalysisConfigPort config,
            AnalysisMetricsPort metrics,
            ObjectProvider<HistoricalContextPort> historicalContextPortProvider,
            Clock clock
    ) {
        this.contextPort = contextPort;
        this.evidenceSelector = evidenceSelector;
        this.budgetManager = budgetManager;
        this.config = config;
        this.metrics = metrics;
        this.historicalContextPort = historicalContextPortProvider != null
                ? historicalContextPortProvider.getIfAvailable()
                : null;
        this.clock = clock;
    }

    public InvestigationContext build(InvestigationJob job) {
        long startNanos = System.nanoTime();
        Instant now = Instant.now(clock);
        Instant deadline = now.plus(config.maxContextBuildDuration());

        IncidentSnapshot incident = contextPort.loadIncidentSnapshot(job.getProjectId(), job.getIncidentId());
        ServiceSnapshot service = contextPort.loadServiceSnapshot(job.getProjectId(), job.getServiceId()).orElse(null);

        String ruleName = null;
        if (incident.detection() != null && incident.detection().ruleId() != null) {
            ruleName = contextPort.loadDetectionRule(job.getProjectId(), incident.detection().ruleId())
                    .map(IncidentContextPort.DetectionRuleSnapshot::name)
                    .orElse(null);
        }

        // Gather relevant logs within a bounded historical window around firstObservedAt/createdAt
        Instant anchorEnd = incident.createdAt() != null ? incident.createdAt().plusSeconds(60) : now;
        Instant anchorStart = (incident.firstObservedAt() != null ? incident.firstObservedAt() : anchorEnd)
                .minusSeconds(300);

        Map<UUID, LogSample> deduplicatedLogs = new LinkedHashMap<>();
        List<UUID> attachedLogIds = incident.attachedEvidence().stream()
                .filter(e -> "LOG_EVENT".equals(e.evidenceType()))
                .map(e -> parseUuidOrNull(e.sourceResourceId()))
                .filter(Objects::nonNull)
                .toList();
        if (!attachedLogIds.isEmpty()) {
            for (LogSample s : contextPort.loadLogsByIds(job.getProjectId(), attachedLogIds)) {
                deduplicatedLogs.putIfAbsent(s.logId(), s);
            }
        }

        if (Instant.now(clock).isBefore(deadline)) {
            List<LogSample> windowLogs = contextPort.loadRelevantLogs(
                    job.getProjectId(),
                    job.getServiceId(),
                    job.getEnvironment(),
                    anchorStart,
                    anchorEnd,
                    null,
                    null,
                    null,
                    config.maxLogCount()
            );
            for (LogSample s : windowLogs) {
                deduplicatedLogs.putIfAbsent(s.logId(), s);
            }

            if (job.isIncludeRelatedTraceLogs() && Instant.now(clock).isBefore(deadline)) {
                List<String> traceIds = deduplicatedLogs.values().stream()
                        .map(LogSample::traceId)
                        .filter(t -> t != null && !t.isBlank())
                        .distinct()
                        .limit(3)
                        .toList();
                for (String traceId : traceIds) {
                    if (!Instant.now(clock).isBefore(deadline)) {
                        break;
                    }
                    List<LogSample> traceLogs = contextPort.loadRelevantLogs(
                            job.getProjectId(),
                            job.getServiceId(),
                            job.getEnvironment(),
                            anchorStart.minusSeconds(300),
                            anchorEnd.plusSeconds(120),
                            traceId,
                            null,
                            null,
                            25
                    );
                    for (LogSample s : traceLogs) {
                        deduplicatedLogs.putIfAbsent(s.logId(), s);
                    }
                }
            }
        }

        SelectionResult selected = evidenceSelector.selectAndCompress(
                job.getId(),
                incident,
                new ArrayList<>(deduplicatedLogs.values()),
                config.maxLogCount(),
                config.maxEvidenceItems(),
                now
        );

        List<TimelineFact> timelineFacts = job.isIncludeTimeline() && incident.timeline() != null
                ? incident.timeline().stream()
                .map(t -> new TimelineFact(
                        t.eventType(),
                        ContextSanitizer.sanitizeAndBound(t.summary(), 300),
                        t.occurredAt()
                ))
                .toList()
                : List.of();

        List<HumanNote> humanNotes = incident.humanNotes() == null
                ? List.of()
                : incident.humanNotes().stream()
                .map(n -> new HumanNote(
                        n.commentType(),
                        ContextSanitizer.sanitizeAndBound(n.sanitizedContent(), 800),
                        n.createdAt()
                ))
                .toList();

        List<HistoricalResolutionFact> resolutions = incident.resolutions() == null
                ? List.of()
                : incident.resolutions().stream()
                .map(r -> new HistoricalResolutionFact(
                        ContextSanitizer.sanitizeAndBound(r.summary(), 400),
                        ContextSanitizer.sanitizeAndBound(r.rootCause(), 400),
                        r.rootCauseStatus(),
                        ContextSanitizer.sanitizeAndBound(r.remediationActions(), 400),
                        r.resolvedAt()
                ))
                .toList();

        // Phase 09 optional historical RAG hook (returns empty in Phase 08 or when RAG disabled)
        List<KnowledgeCitationFact> ragCitations = List.of();
        List<String> ragLimitations = List.of();
        if (historicalContextPort != null) {
            if (incident.detection() != null) {
                historicalContextPort.findSimilarHistoricalIncidents(
                        job.getProjectId(), job.getServiceId(), incident.detection().fingerprint(), 3
                );
            }
            String dominantException = selected.logGroups().stream()
                    .map(InvestigationContext.CompressedLogGroup::exceptionType)
                    .filter(e -> e != null && !e.isBlank())
                    .findFirst()
                    .orElse(null);
            List<String> symptomLines = selected.logGroups().stream()
                    .map(InvestigationContext.CompressedLogGroup::normalizedMessage)
                    .filter(m -> m != null && !m.isBlank())
                    .limit(3)
                    .toList();
            String resolvedServiceName = ContextSanitizer.sanitizeAndBound(
                    service != null ? service.name() : incident.serviceName(), 150
            );
            HistoricalKnowledgeResult ragRes = historicalContextPort.retrieveKnowledgeForInvestigation(
                    new HistoricalRetrievalRequest(
                            job.getProjectId(),
                            job.getId(),
                            job.getServiceId(),
                            job.getEnvironment(),
                            ContextSanitizer.sanitizeAndBound(incident.title(), 255),
                            resolvedServiceName,
                            dominantException,
                            incident.detection() != null ? incident.detection().detectionReason() : null,
                            symptomLines
                    )
            );
            if (ragRes != null) {
                ragCitations = ragRes.citations().stream()
                        .map(c -> new KnowledgeCitationFact(
                                c.citationId(),
                                c.documentId(),
                                c.revision(),
                                c.chunkId(),
                                c.documentType(),
                                ContextSanitizer.sanitizeAndBound(c.sourceTitle(), 255),
                                ContextSanitizer.sanitizeAndBound(c.sourceResourceId(), 128),
                                c.verificationStatus(),
                                ContextSanitizer.sanitizeAndBound(c.sectionOrPage(), 255),
                                ContextSanitizer.sanitizeAndBound(c.sanitizedExcerpt(), 1000),
                                c.score(),
                                c.retrievedAt()
                        ))
                        .toList();
                ragLimitations = ragRes.limitations();
            }
        }

        BudgetedSections budgeted = budgetManager.applyBudget(
                selected.evidenceRegistry(),
                selected.logGroups(),
                timelineFacts,
                humanNotes,
                config.maxInputTokens(),
                config.maxOutputTokens(),
                config.isToolsEnabled()
        );

        boolean truncated = selected.truncated() || budgeted.truncated();
        int omitted = selected.omittedEventCount() + budgeted.droppedItems();

        DetectionSnapshot detSnapshot = incident.detection() == null ? null : new DetectionSnapshot(
                incident.detection().candidateId(),
                incident.detection().episodeId(),
                incident.detection().ruleId(),
                ContextSanitizer.sanitizeAndBound(ruleName, 150),
                incident.detection().ruleType(),
                incident.detection().fingerprint(),
                ContextSanitizer.sanitizeAndBound(incident.detection().detectionReason(), 500),
                incident.detection().observedValue(),
                incident.detection().configuredThreshold(),
                incident.detection().windowSeconds(),
                incident.detection().recoveredAt(),
                ContextSanitizer.sanitizeAndBound(incident.detection().recoveryReason(), 300)
        );

        String hash = computeContextHash(
                incident.incidentId(),
                job.getContextRevision(),
                budgeted.evidenceRegistry(),
                budgeted.logGroups()
        );

        InvestigationContext context = new InvestigationContext(
                job.getId(),
                job.getProjectId(),
                incident.incidentId(),
                incident.reference(),
                ContextSanitizer.sanitizeAndBound(incident.title(), 255),
                ContextSanitizer.sanitizeAndBound(incident.description(), 2000),
                incident.status(),
                incident.severity(),
                incident.source(),
                incident.serviceId(),
                ContextSanitizer.sanitizeAndBound(service != null ? service.name() : incident.serviceName(), 150),
                incident.environment(),
                ContextSanitizer.sanitizeAndBound(service != null ? service.technologyStack() : null, 150),
                ContextSanitizer.sanitizeAndBound(service != null ? service.serviceVersion() : null, 100),
                incident.firstObservedAt(),
                incident.createdAt(),
                detSnapshot,
                budgeted.logGroups(),
                budgeted.evidenceRegistry(),
                budgeted.timelineFacts(),
                budgeted.humanNotes(),
                ContextSanitizer.sanitizeAndBound(incident.humanInvestigationSummary(), 1500),
                ContextSanitizer.sanitizeAndBound(incident.humanSuspectedCause(), 1500),
                resolutions,
                ragCitations,
                ragLimitations,
                hash,
                truncated,
                omitted,
                budgeted.estimatedInputTokens()
        );

        metrics.recordContextBuilt(
                Duration.ofNanos(System.nanoTime() - startNanos),
                truncated,
                context.evidenceRegistry().size()
        );
        return context;
    }

    private UUID parseUuidOrNull(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String computeContextHash(
            UUID incidentId,
            String contextRevision,
            List<?> evidence,
            List<?> groups
    ) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String material = incidentId + "|" + contextRevision + "|" + evidence.size() + "|" + groups.size()
                    + "|" + evidence.toString();
            byte[] digest = md.digest(material.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }
}
