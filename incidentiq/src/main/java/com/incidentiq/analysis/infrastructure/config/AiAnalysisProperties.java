package com.incidentiq.analysis.infrastructure.config;

import com.incidentiq.analysis.domain.model.LlmProvider;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.ai")
public class AiAnalysisProperties {

    private boolean enabled = false;

    @NotBlank
    private String provider = "ollama";

    @Valid
    private final Consumer consumer = new Consumer();

    @Valid
    private final AutomaticAnalysis automaticAnalysis = new AutomaticAnalysis();

    @Valid
    private final Jobs jobs = new Jobs();

    @Valid
    private final Context context = new Context();

    @Valid
    private final Tools tools = new Tools();

    @Valid
    private final ProviderSettings providerSettings = new ProviderSettings();

    @Valid
    private final Pricing pricing = new Pricing();

    @Valid
    private final Evaluation evaluation = new Evaluation();

    @PostConstruct
    void validateSelectedProvider() {
        LlmProvider selected = LlmProvider.fromString(provider);
        if (enabled && selected == LlmProvider.OPENAI
                && (providerSettings.getOpenaiApiKey() == null || providerSettings.getOpenaiApiKey().isBlank())) {
            throw new IllegalStateException(
                    "OPENAI_API_KEY (incidentiq.ai.provider-settings.openai-api-key) is required when incidentiq.ai.enabled=true and provider=openai"
            );
        }
        if (enabled && selected == LlmProvider.OLLAMA
                && (providerSettings.getOllamaBaseUrl() == null || providerSettings.getOllamaBaseUrl().isBlank())) {
            throw new IllegalStateException("OLLAMA_BASE_URL is required when provider=ollama");
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public Consumer getConsumer() { return consumer; }
    public AutomaticAnalysis getAutomaticAnalysis() { return automaticAnalysis; }
    public Jobs getJobs() { return jobs; }
    public Context getContext() { return context; }
    public Tools getTools() { return tools; }
    public ProviderSettings getProviderSettings() { return providerSettings; }
    public Pricing getPricing() { return pricing; }
    public Evaluation getEvaluation() { return evaluation; }

    public static class Consumer {
        @NotBlank
        private String groupId = "incidentiq-ai-analysis-v1";
        @Min(1)
        @Max(16)
        private int concurrency = 2;

        public String getGroupId() { return groupId; }
        public void setGroupId(String groupId) { this.groupId = groupId; }
        public int getConcurrency() { return concurrency; }
        public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
    }

    public static class AutomaticAnalysis {
        private boolean enabled = true;
        @NotEmpty
        private List<String> eligibleSeverities = List.of("HIGH", "CRITICAL");

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public List<String> getEligibleSeverities() { return eligibleSeverities; }
        public void setEligibleSeverities(List<String> eligibleSeverities) { this.eligibleSeverities = eligibleSeverities; }
    }

    public static class Jobs {
        @Min(1)
        @Max(16)
        private int maxConcurrent = 2;
        @NotNull
        private Duration pollInterval = Duration.ofSeconds(1);
        @NotNull
        private Duration leaseDuration = Duration.ofSeconds(120);
        @Min(1)
        @Max(10)
        private int maxAttempts = 3;
        @NotNull
        private Duration initialBackoff = Duration.ofSeconds(5);
        @NotNull
        private Duration maxBackoff = Duration.ofMinutes(5);
        @Min(1)
        @Max(500)
        private int manualRateLimitPerMinute = 10;

        public int getMaxConcurrent() { return maxConcurrent; }
        public void setMaxConcurrent(int maxConcurrent) { this.maxConcurrent = maxConcurrent; }
        public Duration getPollInterval() { return pollInterval; }
        public void setPollInterval(Duration pollInterval) { this.pollInterval = pollInterval; }
        public Duration getLeaseDuration() { return leaseDuration; }
        public void setLeaseDuration(Duration leaseDuration) { this.leaseDuration = leaseDuration; }
        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
        public Duration getInitialBackoff() { return initialBackoff; }
        public void setInitialBackoff(Duration initialBackoff) { this.initialBackoff = initialBackoff; }
        public Duration getMaxBackoff() { return maxBackoff; }
        public void setMaxBackoff(Duration maxBackoff) { this.maxBackoff = maxBackoff; }
        public int getManualRateLimitPerMinute() { return manualRateLimitPerMinute; }
        public void setManualRateLimitPerMinute(int manualRateLimitPerMinute) { this.manualRateLimitPerMinute = manualRateLimitPerMinute; }
    }

    public static class Context {
        @Min(5)
        @Max(500)
        private int maxLogCount = 100;
        @Min(5)
        @Max(200)
        private int maxEvidenceItems = 50;
        @Min(500)
        @Max(128000)
        private int maxInputTokens = 8000;
        @Min(256)
        @Max(16000)
        private int maxOutputTokens = 2000;
        @NotNull
        private Duration maxBuildDuration = Duration.ofSeconds(10);

        public int getMaxLogCount() { return maxLogCount; }
        public void setMaxLogCount(int maxLogCount) { this.maxLogCount = maxLogCount; }
        public int getMaxEvidenceItems() { return maxEvidenceItems; }
        public void setMaxEvidenceItems(int maxEvidenceItems) { this.maxEvidenceItems = maxEvidenceItems; }
        public int getMaxInputTokens() { return maxInputTokens; }
        public void setMaxInputTokens(int maxInputTokens) { this.maxInputTokens = maxInputTokens; }
        public int getMaxOutputTokens() { return maxOutputTokens; }
        public void setMaxOutputTokens(int maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }
        public Duration getMaxBuildDuration() { return maxBuildDuration; }
        public void setMaxBuildDuration(Duration maxBuildDuration) { this.maxBuildDuration = maxBuildDuration; }
    }

    public static class Tools {
        private boolean enabled = false;
        @Min(0)
        @Max(20)
        private int maxCalls = 5;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getMaxCalls() { return maxCalls; }
        public void setMaxCalls(int maxCalls) { this.maxCalls = maxCalls; }
    }

    public static class ProviderSettings {
        @NotNull
        private Duration requestTimeout = Duration.ofSeconds(60);
        @Min(1)
        @Max(50)
        private int circuitBreakerFailureThreshold = 5;
        @NotNull
        private Duration circuitBreakerOpenDuration = Duration.ofSeconds(60);
        private String openaiApiKey = "";
        @NotBlank
        private String openaiBaseUrl = "https://api.openai.com";
        @NotBlank
        private String openaiModel = "gpt-4o-mini";
        @NotBlank
        private String ollamaBaseUrl = "http://localhost:11434";
        @NotBlank
        private String ollamaModel = "llama3.2";

        public Duration getRequestTimeout() { return requestTimeout; }
        public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
        public int getCircuitBreakerFailureThreshold() { return circuitBreakerFailureThreshold; }
        public void setCircuitBreakerFailureThreshold(int circuitBreakerFailureThreshold) { this.circuitBreakerFailureThreshold = circuitBreakerFailureThreshold; }
        public Duration getCircuitBreakerOpenDuration() { return circuitBreakerOpenDuration; }
        public void setCircuitBreakerOpenDuration(Duration circuitBreakerOpenDuration) { this.circuitBreakerOpenDuration = circuitBreakerOpenDuration; }
        public String getOpenaiApiKey() { return openaiApiKey; }
        public void setOpenaiApiKey(String openaiApiKey) { this.openaiApiKey = openaiApiKey; }
        public String getOpenaiBaseUrl() { return openaiBaseUrl; }
        public void setOpenaiBaseUrl(String openaiBaseUrl) { this.openaiBaseUrl = openaiBaseUrl; }
        public String getOpenaiModel() { return openaiModel; }
        public void setOpenaiModel(String openaiModel) { this.openaiModel = openaiModel; }
        public String getOllamaBaseUrl() { return ollamaBaseUrl; }
        public void setOllamaBaseUrl(String ollamaBaseUrl) { this.ollamaBaseUrl = ollamaBaseUrl; }
        public String getOllamaModel() { return ollamaModel; }
        public void setOllamaModel(String ollamaModel) { this.ollamaModel = ollamaModel; }
    }

    public static class Pricing {
        @NotBlank
        private String version = "2026-12-v1";
        @NotNull
        @DecimalMin("0.0")
        private BigDecimal openaiInputPer1kUsd = new BigDecimal("0.00015");
        @NotNull
        @DecimalMin("0.0")
        private BigDecimal openaiOutputPer1kUsd = new BigDecimal("0.00060");

        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public BigDecimal getOpenaiInputPer1kUsd() { return openaiInputPer1kUsd; }
        public void setOpenaiInputPer1kUsd(BigDecimal openaiInputPer1kUsd) { this.openaiInputPer1kUsd = openaiInputPer1kUsd; }
        public BigDecimal getOpenaiOutputPer1kUsd() { return openaiOutputPer1kUsd; }
        public void setOpenaiOutputPer1kUsd(BigDecimal openaiOutputPer1kUsd) { this.openaiOutputPer1kUsd = openaiOutputPer1kUsd; }
    }

    public static class Evaluation {
        private boolean liveProviderEnabled = false;

        public boolean isLiveProviderEnabled() { return liveProviderEnabled; }
        public void setLiveProviderEnabled(boolean liveProviderEnabled) { this.liveProviderEnabled = liveProviderEnabled; }
    }
}
