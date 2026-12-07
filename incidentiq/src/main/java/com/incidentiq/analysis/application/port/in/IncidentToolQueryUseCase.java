package com.incidentiq.analysis.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Server-side project- and incident-scoped read-only tool backend invoked by Spring AI tool callbacks.
 * Never accepts arbitrary projectId or incidentId from model arguments.
 */
public interface IncidentToolQueryUseCase {

    String getIncidentDetails(UUID projectId, UUID incidentId);

    List<String> getIncidentEvidence(UUID projectId, UUID incidentId, int limit);

    List<String> searchIncidentLogs(UUID projectId, UUID incidentId, String level, String keyword, String traceId, int limit);

    String getDetectionRuleDetails(UUID projectId, UUID incidentId);

    String getServiceMetadata(UUID projectId, UUID incidentId);

    List<String> getIncidentTimeline(UUID projectId, UUID incidentId, int limit);
}
