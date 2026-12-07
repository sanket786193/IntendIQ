package com.incidentiq.incident.application.result;

import java.time.Instant;
import java.util.Map;

public record IncidentStatisticsResult(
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
    public record ResponseTimeDistribution(
            long acknowledgedUnder5m,
            long acknowledged5mTo15m,
            long acknowledgedOver15m,
            long resolvedUnder30m,
            long resolved30mTo2h,
            long resolvedOver2h
    ) {
    }
}
