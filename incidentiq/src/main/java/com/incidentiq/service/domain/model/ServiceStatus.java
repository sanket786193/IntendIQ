package com.incidentiq.service.domain.model;

/**
 * Administrative lifecycle status of a monitored service (distinct from runtime health).
 */
public enum ServiceStatus {
    ACTIVE,
    DISABLED,
    ARCHIVED
}
