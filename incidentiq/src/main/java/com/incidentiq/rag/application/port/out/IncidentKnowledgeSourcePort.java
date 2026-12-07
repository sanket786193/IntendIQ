package com.incidentiq.rag.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Outbound port decoupling historical incident knowledge construction from {@code incident} internals.
 */
public interface IncidentKnowledgeSourcePort {

    HistoricalIncidentSnapshot loadHistoricalIncident(UUID projectId, UUID incidentId);

    record HistoricalIncidentSnapshot(
            UUID incidentId,
            String incidentReference,
            UUID projectId,
            UUID serviceId,
            String serviceName,
            String environment,
            String title,
            String description,
            String severity,
            String status,
            String ruleType,
            String fingerprint,
            String detectionReason,
            String humanInvestigationSummary,
            String humanSuspectedCause,
            String latestResolutionSummary,
            String latestRootCause,
            String rootCauseStatus,
            String latestRemediationActions,
            Instant resolvedAt,
            String postmortemSummary,
            String postmortemLessonsLearned,
            List<String> postmortemPreventiveActions,
            String postmortemStatus,
            long incidentVersion
    ) {
    }
}
