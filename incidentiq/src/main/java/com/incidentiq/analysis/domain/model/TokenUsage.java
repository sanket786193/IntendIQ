package com.incidentiq.analysis.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TokenUsage(
        UUID id,
        UUID attemptId,
        UUID jobId,
        UUID projectId,
        LlmProvider provider,
        String modelName,
        Long inputTokens,
        Long outputTokens,
        Long totalTokens,
        BigDecimal estimatedCost,
        String currency,
        String pricingVersion,
        UsageSource usageSource,
        Instant createdAt
) {
}
