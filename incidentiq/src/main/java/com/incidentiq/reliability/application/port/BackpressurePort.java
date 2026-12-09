package com.incidentiq.reliability.application.port;

/**
 * Port for admission control, load-shedding, and hysteresis-based backpressure.
 */
public interface BackpressurePort {

    enum WorkClass {
        LOG_INGESTION,
        AUTH_SECURITY,
        AI_INVESTIGATION,
        RULE_SIMULATION,
        KNOWLEDGE_UPLOAD,
        DASHBOARD_QUERY,
        SSE_STREAM
    }

    enum Level {
        NORMAL,
        ELEVATED,
        CRITICAL
    }

    record Decision(boolean admitted, Level level, int retryAfterSeconds, String reason) {
    }

    record Snapshot(
            Level level,
            double dbPoolUtilization,
            long outboxBacklog,
            double aiQueueUtilization,
            double heapUtilization,
            int activeIngestionPermits
    ) {
    }

    Decision evaluateAndAdmit(WorkClass workClass);

    Level currentLevel();

    Snapshot snapshot();
}
