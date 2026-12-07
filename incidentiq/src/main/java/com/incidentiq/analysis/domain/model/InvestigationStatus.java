package com.incidentiq.analysis.domain.model;

public enum InvestigationStatus {
    QUEUED,
    RUNNING,
    RETRY_SCHEDULED,
    COMPLETED,
    FAILED,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }
}
