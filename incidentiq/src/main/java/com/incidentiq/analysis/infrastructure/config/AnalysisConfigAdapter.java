package com.incidentiq.analysis.infrastructure.config;

import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.domain.model.LlmProvider;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class AnalysisConfigAdapter implements AnalysisConfigPort {

    private final AiAnalysisProperties props;

    public AnalysisConfigAdapter(AiAnalysisProperties props) {
        this.props = props;
    }

    @Override public boolean isAiEnabled() { return props.isEnabled(); }
    @Override public LlmProvider defaultProvider() { return LlmProvider.fromString(props.getProvider()); }
    @Override public String consumerGroupId() { return props.getConsumer().getGroupId(); }
    @Override public int consumerConcurrency() { return props.getConsumer().getConcurrency(); }
    @Override public boolean isAutomaticAnalysisEnabled() { return props.getAutomaticAnalysis().isEnabled(); }

    @Override
    public Set<String> eligibleSeverities() {
        return props.getAutomaticAnalysis().getEligibleSeverities().stream()
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override public int maxConcurrentJobs() { return props.getJobs().getMaxConcurrent(); }
    @Override public Duration jobPollInterval() { return props.getJobs().getPollInterval(); }
    @Override public Duration jobLeaseDuration() { return props.getJobs().getLeaseDuration(); }
    @Override public int maxAttempts() { return props.getJobs().getMaxAttempts(); }
    @Override public Duration initialBackoff() { return props.getJobs().getInitialBackoff(); }
    @Override public Duration maxBackoff() { return props.getJobs().getMaxBackoff(); }
    @Override public int manualRateLimitPerMinute() { return props.getJobs().getManualRateLimitPerMinute(); }
    @Override public int maxLogCount() { return props.getContext().getMaxLogCount(); }
    @Override public int maxEvidenceItems() { return props.getContext().getMaxEvidenceItems(); }
    @Override public int maxInputTokens() { return props.getContext().getMaxInputTokens(); }
    @Override public int maxOutputTokens() { return props.getContext().getMaxOutputTokens(); }
    @Override public Duration maxContextBuildDuration() { return props.getContext().getMaxBuildDuration(); }
    @Override public boolean isToolsEnabled() { return props.getTools().isEnabled(); }
    @Override public int maxToolCalls() { return props.getTools().getMaxCalls(); }
    @Override public Duration requestTimeout() { return props.getProviderSettings().getRequestTimeout(); }
    @Override public int circuitBreakerFailureThreshold() { return props.getProviderSettings().getCircuitBreakerFailureThreshold(); }
    @Override public Duration circuitBreakerOpenDuration() { return props.getProviderSettings().getCircuitBreakerOpenDuration(); }
    @Override public String openAiApiKey() { return props.getProviderSettings().getOpenaiApiKey(); }
    @Override public String openAiBaseUrl() { return props.getProviderSettings().getOpenaiBaseUrl(); }
    @Override public String openAiModel() { return props.getProviderSettings().getOpenaiModel(); }
    @Override public String ollamaBaseUrl() { return props.getProviderSettings().getOllamaBaseUrl(); }
    @Override public String ollamaModel() { return props.getProviderSettings().getOllamaModel(); }
    @Override public String pricingVersion() { return props.getPricing().getVersion(); }
    @Override public BigDecimal openAiInputCostPer1kUsd() { return props.getPricing().getOpenaiInputPer1kUsd(); }
    @Override public BigDecimal openAiOutputCostPer1kUsd() { return props.getPricing().getOpenaiOutputPer1kUsd(); }
    @Override public boolean isLiveEvaluationEnabled() { return props.getEvaluation().isLiveProviderEnabled(); }
}
