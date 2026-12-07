package com.incidentiq.analysis.domain.model;

public enum AttemptStatus {
    RUNNING,
    SUCCEEDED,
    FAILED_RETRYABLE,
    FAILED_PERMANENT,
    CANCELLED
}
