package com.incidentiq.analysis.application.port.out;

import java.util.UUID;

public interface AnalysisRateLimiterPort {
    void checkAndConsumeManualRequestQuota(UUID projectId, int maxRequestsPerMinute);
}
