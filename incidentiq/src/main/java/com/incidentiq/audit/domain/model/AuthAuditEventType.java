package com.incidentiq.audit.domain.model;

/**
 * Security and authentication event types recorded in the audit log.
 */
public enum AuthAuditEventType {
    USER_REGISTERED,
    LOGIN_SUCCEEDED,
    LOGIN_FAILED,
    TOKEN_REFRESHED,
    REFRESH_TOKEN_REUSE_DETECTED,
    LOGOUT_SUCCEEDED,
    PASSWORD_CHANGED,
    ACCESS_DENIED,
    ACCOUNT_LOCKED,
    ACCOUNT_DISABLED
}
