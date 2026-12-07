package com.incidentiq.notification.domain.model;

public enum DeliveryStatus {
    PENDING,
    PROCESSING,
    RETRY_SCHEDULED,
    SENT,
    FAILED,
    SUPPRESSED,
    DEAD_LETTER;

    public boolean isTerminal() {
        return this == SENT || this == FAILED || this == SUPPRESSED || this == DEAD_LETTER;
    }
}
