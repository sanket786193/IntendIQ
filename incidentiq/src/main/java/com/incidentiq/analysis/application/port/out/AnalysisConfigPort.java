package com.incidentiq.analysis.application.port.out;

import com.incidentiq.analysis.domain.model.LlmProvider;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Set;

public interface AnalysisConfigPort {

    boolean isAiEnabled();

    LlmProvider defaultProvider();

    String consumerGroupId();

    int consumerConcurrency();

    boolean isAutomaticAnalysisEnabled();

    Set<String> eligibleSeverities();

    int maxConcurrentJobs();

    Duration jobPollInterval();

    Duration jobLeaseDuration();

    int maxAttempts();

    Duration initialBackoff();

    Duration maxBackoff();

    int manualRateLimitPerMinute();

    int maxLogCount();

    int maxEvidenceItems();

    int maxInputTokens();

    int maxOutputTokens();

    Duration maxContextBuildDuration();

    boolean isToolsEnabled();

    int maxToolCalls();

    Duration requestTimeout();

    int circuitBreakerFailureThreshold();

    Duration circuitBreakerOpenDuration();

    String openAiApiKey();

    String openAiBaseUrl();

    String openAiModel();

    String ollamaBaseUrl();

    String ollamaModel();

    String pricingVersion();

    BigDecimal openAiInputCostPer1kUsd();

    BigDecimal openAiOutputCostPer1kUsd();

    boolean isLiveEvaluationEnabled();

    default String defaultModelFor(LlmProvider provider) {
        return switch (provider) {
            case OPENAI -> openAiModel();
            case OLLAMA -> ollamaModel();
            case TEST -> "deterministic-test-v1";
        };
    }
}
