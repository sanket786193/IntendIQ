package com.incidentiq.analysis.infrastructure.web.dto.response;

import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort.ProjectUsageSummary;
import java.math.BigDecimal;
import java.util.Map;

public record ProjectAiUsageResponse(
        long totalJobs,
        long completedJobs,
        long failedJobs,
        long totalAttempts,
        long totalInputTokens,
        long totalOutputTokens,
        long totalTokens,
        BigDecimal totalEstimatedCostUsd,
        String currency,
        Map<String, Long> tokensByProvider
) {
    public static ProjectAiUsageResponse from(ProjectUsageSummary u) {
        return new ProjectAiUsageResponse(
                u.totalJobs(),
                u.completedJobs(),
                u.failedJobs(),
                u.totalAttempts(),
                u.totalInputTokens(),
                u.totalOutputTokens(),
                u.totalTokens(),
                u.totalEstimatedCostUsd(),
                "USD",
                u.tokensByProvider()
        );
    }
}
