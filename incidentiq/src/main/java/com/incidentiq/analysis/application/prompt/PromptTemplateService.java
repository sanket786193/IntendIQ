package com.incidentiq.analysis.application.prompt;

import com.incidentiq.analysis.application.port.out.PromptTemplatePort;
import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.InvestigationContext;
import com.incidentiq.analysis.domain.model.InvestigationContext.CompressedLogGroup;
import com.incidentiq.analysis.domain.model.InvestigationContext.HistoricalResolutionFact;
import com.incidentiq.analysis.domain.model.InvestigationContext.HumanNote;
import com.incidentiq.analysis.domain.model.InvestigationContext.TimelineFact;
import com.incidentiq.analysis.domain.model.InvestigationType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Renders versioned prompt templates using explicit variable substitution.
 * Strictly separates system instructions from delimited untrusted operational evidence.
 */
@Service
public class PromptTemplateService {

    public static final String PROMPT_VERSION_ROOT_CAUSE = "root-cause-v1";
    public static final String PROMPT_VERSION_RAG_ROOT_CAUSE = "rag-root-cause-v1";
    public static final String PROMPT_VERSION_SUMMARY = "incident-summary-v1";
    private static final String SYSTEM_TEMPLATE = "prompts/analysis/root-cause-system-v1.txt";
    private static final String USER_TEMPLATE = "prompts/analysis/root-cause-user-v1.txt";
    private static final String RAG_SYSTEM_TEMPLATE = "prompts/rag/rag-root-cause-system-v1.txt";
    private static final String RAG_USER_TEMPLATE = "prompts/rag/rag-root-cause-user-v1.txt";
    private static final String SUMMARY_TEMPLATE = "prompts/analysis/incident-summary-v1.txt";
    private static final String CORRECTION_TEMPLATE = "prompts/analysis/response-correction-v1.txt";

    private final PromptTemplatePort templatePort;

    public PromptTemplateService(PromptTemplatePort templatePort) {
        this.templatePort = templatePort;
    }

    public String promptVersionFor(InvestigationType type) {
        return type == InvestigationType.SUMMARY_ONLY ? PROMPT_VERSION_SUMMARY : PROMPT_VERSION_ROOT_CAUSE;
    }

    public RenderedPrompt renderInvestigationPrompt(
            InvestigationType type,
            InvestigationContext ctx,
            String formatInstructions
    ) {
        boolean useRag = type != InvestigationType.SUMMARY_ONLY
                && ctx.knowledgeCitations() != null
                && !ctx.knowledgeCitations().isEmpty();
        String systemPrompt = templatePort.loadTemplate(useRag ? RAG_SYSTEM_TEMPLATE : SYSTEM_TEMPLATE);
        Map<String, String> vars = buildVariables(type, ctx, formatInstructions);
        String templatePath = type == InvestigationType.SUMMARY_ONLY
                ? SUMMARY_TEMPLATE
                : (useRag ? RAG_USER_TEMPLATE : USER_TEMPLATE);
        String userTemplate = templatePort.loadTemplate(templatePath);
        String renderedUser = substitute(userTemplate, vars);
        String version = type == InvestigationType.SUMMARY_ONLY
                ? PROMPT_VERSION_SUMMARY
                : (useRag ? PROMPT_VERSION_RAG_ROOT_CAUSE : PROMPT_VERSION_ROOT_CAUSE);
        return new RenderedPrompt(version, systemPrompt, renderedUser);
    }

    public String renderCorrectionPrompt(
            List<String> validationErrors,
            List<String> registeredEvidenceIds,
            String previousOutputSnippet
    ) {
        String template = templatePort.loadTemplate(CORRECTION_TEMPLATE);
        Map<String, String> vars = Map.of(
                "validationErrors", String.join("; ", validationErrors),
                "registeredEvidenceIds", String.join(", ", registeredEvidenceIds),
                "previousResponseSnippet", previousOutputSnippet == null ? ""
                        : (previousOutputSnippet.length() > 1500 ? previousOutputSnippet.substring(0, 1500) : previousOutputSnippet)
        );
        return substitute(template, vars);
    }

    private Map<String, String> buildVariables(
            InvestigationType type,
            InvestigationContext ctx,
            String formatInstructions
    ) {
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("investigationType", type.name());
        vars.put("contextHash", ctx.contextHash());
        vars.put("contextTruncated", String.valueOf(ctx.truncated()));
        vars.put("omittedEventCount", String.valueOf(ctx.omittedEventCount()));
        vars.put("incidentReference", nonNull(ctx.incidentReference()));
        vars.put("incidentTitle", nonNull(ctx.title()));
        vars.put("incidentStatus", nonNull(ctx.status()));
        vars.put("incidentSeverity", nonNull(ctx.severity()));
        vars.put("incidentSource", nonNull(ctx.source()));
        vars.put("environment", nonNull(ctx.environment()));
        vars.put("firstObservedAt", ctx.firstObservedAt() != null ? ctx.firstObservedAt().toString() : "UNKNOWN");
        vars.put("createdAt", ctx.createdAt() != null ? ctx.createdAt().toString() : "UNKNOWN");
        vars.put("serviceName", nonNull(ctx.serviceName()));
        vars.put("technologyStack", ctx.technologyStack() != null ? ctx.technologyStack() : "UNSPECIFIED");
        vars.put("serviceVersion", ctx.serviceVersion() != null ? ctx.serviceVersion() : "UNSPECIFIED");
        vars.put("detectionSection", formatDetection(ctx));
        vars.put("evidenceRegistrySection", formatEvidenceRegistry(ctx.evidenceRegistry()));
        vars.put("registeredEvidenceIds", ctx.evidenceRegistry().stream()
                .map(EvidenceReference::evidenceIdentifier)
                .collect(Collectors.joining(", ")));
        vars.put("logGroupsSection", formatLogGroups(ctx.logGroups()));
        vars.put("historySection", formatHistory(ctx));
        vars.put("historicalIncidentsSection", formatKnowledgeSection(ctx, true, false));
        vars.put("runbooksSection", formatKnowledgeSection(ctx, false, true));
        vars.put("technicalDocsSection", formatKnowledgeSection(ctx, false, false));
        vars.put("historicalLimitationsSection", formatHistoricalLimitations(ctx));
        vars.put("formatInstructions", formatInstructions != null ? formatInstructions : "Return valid JSON only.");
        return vars;
    }

    private String formatKnowledgeSection(InvestigationContext ctx, boolean historicalIncidentsOnly, boolean runbooksOnly) {
        if (ctx.knowledgeCitations() == null || ctx.knowledgeCitations().isEmpty()) {
            return "(none retrieved)";
        }
        StringBuilder sb = new StringBuilder();
        for (InvestigationContext.KnowledgeCitationFact k : ctx.knowledgeCitations()) {
            String t = k.documentType();
            boolean isHistorical = "HISTORICAL_INCIDENT".equals(t) || "INCIDENT_RESOLUTION".equals(t) || "POSTMORTEM".equals(t);
            boolean isRunbook = "RUNBOOK".equals(t) || "TROUBLESHOOTING_GUIDE".equals(t);
            if (historicalIncidentsOnly && !isHistorical) continue;
            if (runbooksOnly && !isRunbook) continue;
            if (!historicalIncidentsOnly && !runbooksOnly && (isHistorical || isRunbook)) continue;

            sb.append("- ").append(k.citationId())
                    .append(" [").append(t).append(" | status=").append(k.verificationStatus())
                    .append(" | rev=").append(k.revision())
                    .append(k.sourceResourceId() != null ? " | ref=" + k.sourceResourceId() : "")
                    .append(k.sectionOrPage() != null ? " | section=" + k.sectionOrPage() : "")
                    .append("] ").append(k.sourceTitle()).append(": ")
                    .append(k.sanitizedExcerpt()).append('\n');
        }
        return sb.isEmpty() ? "(none retrieved)" : sb.toString();
    }

    private String formatHistoricalLimitations(InvestigationContext ctx) {
        if (ctx.historicalKnowledgeLimitations() == null || ctx.historicalKnowledgeLimitations().isEmpty()) {
            return "Historical knowledge matches are supporting context only and do not prove identical causation.";
        }
        return String.join("; ", ctx.historicalKnowledgeLimitations());
    }

    private String formatDetection(InvestigationContext ctx) {
        if (ctx.detection() == null) {
            return "Manual incident — no automated detection rule snapshot.";
        }
        var d = ctx.detection();
        return "Rule=" + nonNull(d.ruleName()) + " (" + nonNull(d.ruleType()) + ")"
                + ", observed=" + d.observedValue()
                + ", threshold=" + d.threshold()
                + ", windowSeconds=" + d.windowSeconds()
                + ", fingerprint=" + nonNull(d.fingerprint())
                + ", reason=" + nonNull(d.detectionReason())
                + (d.recoveredAt() != null ? ", recoveredAt=" + d.recoveredAt() : "");
    }

    private String formatEvidenceRegistry(List<EvidenceReference> registry) {
        if (registry.isEmpty()) {
            return "(none)";
        }
        StringBuilder sb = new StringBuilder();
        for (EvidenceReference e : registry) {
            sb.append("- ").append(e.evidenceIdentifier())
                    .append(" [").append(e.evidenceType()).append("] ")
                    .append("(sourceId=").append(e.sourceResourceId())
                    .append(e.sourceTimestamp() != null ? ", at=" + e.sourceTimestamp() : "")
                    .append("): ").append(e.sanitizedSummary()).append('\n');
        }
        return sb.toString();
    }

    private String formatLogGroups(List<CompressedLogGroup> groups) {
        if (groups.isEmpty()) {
            return "(no operational log groups available)";
        }
        StringBuilder sb = new StringBuilder();
        for (CompressedLogGroup g : groups) {
            sb.append("- [").append(g.level()).append("] ")
                    .append(g.exceptionType() != null ? g.exceptionType() + ": " : "")
                    .append(g.normalizedMessage())
                    .append(" | occurrences=").append(g.occurrences())
                    .append(", firstObserved=").append(g.firstObserved())
                    .append(", lastObserved=").append(g.lastObserved())
                    .append(", evidenceIds=").append(g.representativeEvidenceIds());
            if (g.topStackFrame() != null && !g.topStackFrame().isBlank()) {
                sb.append(", topFrame=").append(g.topStackFrame());
            }
            if (g.sampleTraceId() != null && !g.sampleTraceId().isBlank()) {
                sb.append(", traceId=").append(g.sampleTraceId());
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private String formatHistory(InvestigationContext ctx) {
        StringBuilder sb = new StringBuilder();
        if (ctx.humanInvestigationSummary() != null && !ctx.humanInvestigationSummary().isBlank()) {
            sb.append("Human Investigation Summary: ").append(ctx.humanInvestigationSummary()).append('\n');
        }
        if (ctx.humanSuspectedCause() != null && !ctx.humanSuspectedCause().isBlank()) {
            sb.append("Human Suspected Cause (unverified hypothesis): ").append(ctx.humanSuspectedCause()).append('\n');
        }
        for (TimelineFact t : ctx.timelineFacts()) {
            sb.append("Timeline [").append(t.occurredAt()).append("] ").append(t.eventType())
                    .append(": ").append(t.summary()).append('\n');
        }
        for (HumanNote n : ctx.humanNotes()) {
            sb.append("Note [").append(n.commentType()).append(" @ ").append(n.createdAt()).append("]: ")
                    .append(n.sanitizedContent()).append('\n');
        }
        for (HistoricalResolutionFact r : ctx.historicalResolutions()) {
            sb.append("Prior Resolution (").append(r.rootCauseStatus()).append("): ")
                    .append(r.summary()).append(" rootCause=").append(nonNull(r.rootCause())).append('\n');
        }
        return sb.isEmpty() ? "(none)" : sb.toString();
    }

    private String substitute(String template, Map<String, String> variables) {
        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            result = result.replace(placeholder, entry.getValue() != null ? entry.getValue() : "");
        }
        if (result.contains("{{")) {
            throw new InvalidAnalysisInputException("Unresolved template variable in prompt rendering");
        }
        return result;
    }

    private String nonNull(String val) {
        return val == null ? "" : val;
    }

    public record RenderedPrompt(
            String promptVersion,
            String systemPrompt,
            String userPrompt
    ) {
    }
}
