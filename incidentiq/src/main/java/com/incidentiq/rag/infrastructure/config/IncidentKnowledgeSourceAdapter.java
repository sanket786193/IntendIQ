package com.incidentiq.rag.infrastructure.config;

import com.incidentiq.incident.application.port.in.IncidentAiContextQueryPort;
import com.incidentiq.incident.application.port.in.IncidentAiContextQueryPort.PostmortemSnapshot;
import com.incidentiq.incident.application.result.IncidentAiContext;
import com.incidentiq.incident.application.result.IncidentAiContext.ResolutionItem;
import com.incidentiq.rag.application.port.out.IncidentKnowledgeSourcePort;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class IncidentKnowledgeSourceAdapter implements IncidentKnowledgeSourcePort {

    private final IncidentAiContextQueryPort incidentQueryPort;

    public IncidentKnowledgeSourceAdapter(IncidentAiContextQueryPort incidentQueryPort) {
        this.incidentQueryPort = incidentQueryPort;
    }

    @Override
    public HistoricalIncidentSnapshot loadHistoricalIncident(UUID projectId, UUID incidentId) {
        IncidentAiContext ctx = incidentQueryPort.getAiContextForSystem(projectId, incidentId);
        ResolutionItem latestRes = ctx.historicalResolutions() == null ? null
                : ctx.historicalResolutions().stream()
                .max(Comparator.comparing(ResolutionItem::resolvedAt))
                .orElse(null);

        Optional<PostmortemSnapshot> pm = incidentQueryPort.findPostmortemForSystem(projectId, incidentId);

        return new HistoricalIncidentSnapshot(
                ctx.incidentId(),
                ctx.reference(),
                ctx.projectId(),
                ctx.serviceId(),
                ctx.serviceName(),
                ctx.environment(),
                ctx.title(),
                ctx.description(),
                ctx.severity().name(),
                ctx.status().name(),
                ctx.detection() != null ? ctx.detection().ruleType() : null,
                ctx.detection() != null ? ctx.detection().fingerprint() : null,
                ctx.detection() != null ? ctx.detection().detectionReason() : null,
                ctx.humanInvestigationSummary(),
                ctx.humanSuspectedCause(),
                latestRes != null ? latestRes.summary() : null,
                latestRes != null && latestRes.rootCause() != null ? latestRes.rootCause()
                        : pm.map(PostmortemSnapshot::rootCause).orElse(null),
                latestRes != null && latestRes.rootCauseStatus() != null ? latestRes.rootCauseStatus().name() : "UNVERIFIED",
                latestRes != null ? latestRes.remediationActions()
                        : pm.map(PostmortemSnapshot::resolutionActions).orElse(null),
                latestRes != null ? latestRes.resolvedAt() : ctx.resolvedAt(),
                pm.map(PostmortemSnapshot::summary).orElse(null),
                pm.map(PostmortemSnapshot::lessonsLearned).orElse(null),
                pm.map(PostmortemSnapshot::preventiveActions).orElse(java.util.List.of()),
                pm.map(PostmortemSnapshot::status).orElse(null),
                0L
        );
    }
}
