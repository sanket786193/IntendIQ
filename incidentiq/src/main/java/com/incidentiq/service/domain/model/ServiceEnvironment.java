package com.incidentiq.service.domain.model;

/**
 * Supported deployment environments for monitored services.
 */
public enum ServiceEnvironment {
    DEVELOPMENT("dev"),
    STAGING("stg"),
    PRODUCTION("prod");

    private final String shortCode;

    ServiceEnvironment(String shortCode) {
        this.shortCode = shortCode;
    }

    public String shortCode() {
        return shortCode;
    }
}
