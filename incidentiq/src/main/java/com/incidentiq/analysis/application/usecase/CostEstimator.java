package com.incidentiq.analysis.application.usecase;

import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.TokenUsage;
import com.incidentiq.analysis.domain.model.UsageSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Computes conservative estimated USD costs from configurable pricing settings.
 * Never fabricates provider billing when usage metadata is unavailable; local Ollama
 * compute is recorded with zero API charge.
 */
@Component
public class CostEstimator {

    private final AnalysisConfigPort config;

    public CostEstimator(AnalysisConfigPort config) {
        this.config = config;
    }

    public TokenUsage buildUsageRecord(
            UUID attemptId,
            UUID jobId,
            UUID projectId,
            LlmProvider provider,
            String modelName,
            Long inputTokens,
            Long outputTokens,
            Long totalTokens,
            UsageSource source,
            Instant now
    ) {
        Long resolvedTotal = totalTokens;
        if (resolvedTotal == null && inputTokens != null && outputTokens != null) {
            resolvedTotal = inputTokens + outputTokens;
        }
        UsageSource resolvedSource = source != null
                ? source
                : (resolvedTotal != null ? UsageSource.PROVIDER_REPORTED : UsageSource.UNAVAILABLE);

        BigDecimal estimatedCost = null;
        if (provider == LlmProvider.OLLAMA || provider == LlmProvider.TEST) {
            estimatedCost = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        } else if (provider == LlmProvider.OPENAI && inputTokens != null && outputTokens != null) {
            BigDecimal inCost = BigDecimal.valueOf(inputTokens)
                    .divide(BigDecimal.valueOf(1000), 8, RoundingMode.HALF_UP)
                    .multiply(config.openAiInputCostPer1kUsd());
            BigDecimal outCost = BigDecimal.valueOf(outputTokens)
                    .divide(BigDecimal.valueOf(1000), 8, RoundingMode.HALF_UP)
                    .multiply(config.openAiOutputCostPer1kUsd());
            estimatedCost = inCost.add(outCost).setScale(6, RoundingMode.HALF_UP);
        }

        return new TokenUsage(
                UUID.randomUUID(),
                attemptId,
                jobId,
                projectId,
                provider,
                modelName,
                inputTokens,
                outputTokens,
                resolvedTotal,
                estimatedCost,
                "USD",
                config.pricingVersion(),
                resolvedSource,
                now
        );
    }
}
