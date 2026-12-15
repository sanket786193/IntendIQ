package com.incidentiq.demo.domain.model;

import java.util.Locale;

public enum DemoScenarioType {
    DB_EXHAUSTION(
            "Database Connection Pool Exhaustion",
            "Payment Service",
            "CRITICAL",
            "HikariPool-1 - Connection is not available, request timed out after 30000ms",
            "java.sql.SQLTransientConnectionException",
            500,
            30012L,
            "ERROR_COUNT >= 3 in 60s"
    ),
    PAYMENT_HTTP_500(
            "Payment Gateway HTTP 500 Spike",
            "Order Service",
            "HIGH",
            "Upstream payment settlement gateway returned HTTP 502/500 across checkout batch",
            "com.commerce.payment.GatewayTimeoutException",
            502,
            4820L,
            "ERROR_RATE > 20% in 60s"
    ),
    REDIS_UNAVAILABILITY(
            "Redis Cache Connection Timeout",
            "Inventory Service",
            "HIGH",
            "Redis command timed out after 1500ms; falling back to primary PostgreSQL inventory lookup",
            "io.lettuce.core.RedisCommandTimeoutException",
            500,
            1540L,
            "LATENCY_THRESHOLD > 1000ms"
    ),
    CRITICAL_FATAL_FAILURE(
            "Critical Authentication Signing Failure",
            "Authentication Service",
            "CRITICAL",
            "FATAL JWKS RSA signing key rotation verification failed; token issuance halted",
            "java.security.SignatureException",
            500,
            920L,
            "CRITICAL_EVENT == FATAL"
    );

    private final String title;
    private final String targetServiceName;
    private final String severity;
    private final String logMessage;
    private final String exceptionType;
    private final int httpStatus;
    private final long latencyMs;
    private final String ruleExpression;

    DemoScenarioType(
            String title,
            String targetServiceName,
            String severity,
            String logMessage,
            String exceptionType,
            int httpStatus,
            long latencyMs,
            String ruleExpression
    ) {
        this.title = title;
        this.targetServiceName = targetServiceName;
        this.severity = severity;
        this.logMessage = logMessage;
        this.exceptionType = exceptionType;
        this.httpStatus = httpStatus;
        this.latencyMs = latencyMs;
        this.ruleExpression = ruleExpression;
    }

    public String title() { return title; }
    public String targetServiceName() { return targetServiceName; }
    public String severity() { return severity; }
    public String logMessage() { return logMessage; }
    public String exceptionType() { return exceptionType; }
    public int httpStatus() { return httpStatus; }
    public long latencyMs() { return latencyMs; }
    public String ruleExpression() { return ruleExpression; }

    public static DemoScenarioType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DemoWorkspaceException("Scenario type is required", DemoWorkspaceException.Reason.VALIDATION);
        }
        try {
            return DemoScenarioType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DemoWorkspaceException("Unsupported demo scenario: " + raw, DemoWorkspaceException.Reason.VALIDATION);
        }
    }
}
