package com.incidentiq.messaging.domain.model;

public enum OutboxStatus {
    PENDING,
    PROCESSING,
    PUBLISHED,
    FAILED;

    public boolean canTransitionTo(OutboxStatus target) {
        return switch (this) {
            case PENDING -> target == PROCESSING || target == FAILED;
            case PROCESSING -> target == PUBLISHED || target == PENDING || target == FAILED;
            case FAILED -> target == PENDING;
            case PUBLISHED -> false;
        };
    }
}
