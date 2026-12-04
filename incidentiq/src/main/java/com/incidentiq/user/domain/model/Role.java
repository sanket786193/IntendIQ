package com.incidentiq.user.domain.model;

/**
 * Global platform-level roles.
 * Project-scoped roles (OWNER, MAINTAINER, RESPONDER, VIEWER) are intentionally separate
 * and belong to the upcoming Project Management module.
 */
public enum Role {
    USER,
    ADMIN
}
