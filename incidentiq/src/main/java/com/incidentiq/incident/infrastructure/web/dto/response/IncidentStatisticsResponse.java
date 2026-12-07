package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult.ResponseTimeDistribution;
import java.time.Instant;
import java.util.Map;

public record IncidentStatisticsResponse(
        Instant periodStart,
        Instant periodEnd,
        long totalIncidents,
        long activeIncidents,
        long resolvedIncidents,
        long mergedIncidents,
        long reopenedIncidents,
        long unassignedIncidents,
        Double meanTimeToDetectSeconds,
        long detectedSampleCount,
        Double meanTimeToAcknowledgeSeconds,
        long acknowledgedSampleCount,
        Double meanTimeToResolveSeconds,
        long resolvedSampleCount,
        Double meanTimeToMitigateSeconds,
        long mitigatedSampleCount,
        Double recurrenceRatePercent,
        Map<String, Long> incidentsBySeverity,
        Map<String, Long> incidentsByService,
        Map<String, Long> incidentsByEnvironment,
        ResponseTimeDistribution responseTimeDistribution
) {
    public static IncidentStatisticsResponse from(IncidentStatisticsResult r) {
        return new IncidentStatisticsResponse(
                r.periodStart(), r.periodEnd(), r.totalIncidents(), r.activeIncidents(),
                r.resolvedIncidents(), r.mergedIncidents(), r.reopenedIncidents(), r.unassignedIncidents(),
                r.meanTimeToDetectSeconds(), r.detectedSampleCount(), r.meanTimeToAcknowledgeSeconds(),
                r.acknowledgedSampleCount(), r.meanTimeToResolveSeconds(), r.resolvedSampleCount(),
                r.meanTimeToMitigateSeconds(), r.mitigatedSampleCount(), r.recurrenceRatePercent(),
                r.incidentsBySeverity(), r.incidentsByService(), r.incidentsByEnvironment(),
                r.responseTimeDistribution()
        );
    }
}
