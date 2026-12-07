package com.incidentiq.rag.domain.model;

public enum IndexingJobStatus {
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
