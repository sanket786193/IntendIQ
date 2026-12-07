package com.incidentiq.messaging.domain.model;

import java.util.Locale;

public enum EventType {
    LOG_INGESTED,
    INCIDENT_DETECTED,
    INCIDENT_CREATED,
    INCIDENT_ACKNOWLEDGED,
    INCIDENT_ASSIGNED,
    INCIDENT_UNASSIGNED,
    INCIDENT_INVESTIGATION_STARTED,
    INCIDENT_SEVERITY_CHANGED,
    INCIDENT_MITIGATED,
    INCIDENT_RESOLVED,
    INCIDENT_REOPENED,
    INCIDENT_MERGED,
    ANALYSIS_REQUESTED,
    ANALYSIS_COMPLETED,
    ANALYSIS_FAILED,
    KNOWLEDGE_INDEXING_REQUESTED,
    KNOWLEDGE_INDEXING_COMPLETED,
    KNOWLEDGE_INDEXING_FAILED,
    KNOWLEDGE_DOCUMENT_DELETED,
    NOTIFICATION_REQUESTED,
    NOTIFICATION_COMPLETED,
    NOTIFICATION_FAILED;

    public static EventType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        return EventType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
