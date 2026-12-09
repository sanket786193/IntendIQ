package com.incidentiq.analysis.infrastructure.ai.openai;

import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.application.port.out.LlmProviderPort;
import com.incidentiq.analysis.domain.exception.LlmProviderException;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.UsageSource;
import com.incidentiq.analysis.infrastructure.ai.mapper.JacksonStructuredOutputCodecAdapter;
import com.incidentiq.analysis.infrastructure.ai.tool.IncidentInvestigationTools;
import com.incidentiq.analysis.infrastructure.ai.tool.IncidentInvestigationTools.ToolSession;
import com.incidentiq.analysis.infrastructure.resilience.ProviderResilienceGuard;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

@Component
public class OpenAiProviderAdapter implements LlmProviderPort {

    private final AnalysisConfigPort config;
    private final ProviderResilienceGuard resilienceGuard;
    private final JacksonStructuredOutputCodecAdapter codec;
    private final IncidentInvestigationTools tools;
    private final MeterRegistry meterRegistry;

    public OpenAiProviderAdapter(
            AnalysisConfigPort config,
            ProviderResilienceGuard resilienceGuard,
            JacksonStructuredOutputCodecAdapter codec,
            IncidentInvestigationTools tools,
            MeterRegistry meterRegistry
    ) {
        this.config = config;
        this.resilienceGuard = resilienceGuard;
        this.codec = codec;
        this.tools = tools;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public boolean supports(LlmProvider provider) {
        return provider == LlmProvider.OPENAI;
    }

    @Override
    public LlmProviderResponse investigate(LlmProviderRequest request) {
        if (config.openAiApiKey() == null || config.openAiApiKey().isBlank()) {
            throw new LlmProviderException(
                    "PROVIDER_AUTH_ERROR",
                    "OPENAI_API_KEY is not configured",
                    false,
                    null,
                    null
            );
        }

        String modelName = request.modelName() != null && !request.modelName().isBlank()
                ? request.modelName()
                : config.openAiModel();

        return resilienceGuard.execute(LlmProvider.OPENAI, request.timeout(), () -> {
            OpenAiChatOptions.Builder optionsBuilder = OpenAiChatOptions.builder()
                    .apiKey(config.openAiApiKey())
                    .baseUrl(config.openAiBaseUrl())
                    .model(modelName)
                    .timeout(request.timeout())
                    .maxCompletionTokens(request.maxOutputTokens())
                    .temperature(0.1)
                    .maxRetries(0)
                    .outputSchema(codec.jsonSchema());

            ToolSession toolSession = null;
            if (request.toolsEnabled() && request.maxToolCalls() > 0) {
                toolSession = tools.createScopedTools(
                        request.projectId(), request.incidentId(), request.maxToolCalls()
                );
                optionsBuilder.toolCallbacks(toolSession.callbacks());
            }

            OpenAiChatModel chatModel = OpenAiChatModel.builder()
                    .options(optionsBuilder.build())
                    .meterRegistry(meterRegistry)
                    .build();

            ChatClient client = ChatClient.create(chatModel);
            var spec = client.prompt()
                    .system(request.systemPrompt())
                    .user(request.userPrompt());
            if (toolSession != null) {
                spec = spec.toolCallbacks(toolSession.callbacks());
            }

            ChatResponse chatResponse = spec.call().chatResponse();
            String content = (chatResponse != null && chatResponse.getResult() != null
                    && chatResponse.getResult().getOutput() != null)
                    ? chatResponse.getResult().getOutput().getText()
                    : null;

            Usage usage = chatResponse != null && chatResponse.getMetadata() != null
                    ? chatResponse.getMetadata().getUsage()
                    : null;
            Long inTokens = usage != null && usage.getPromptTokens() != null ? usage.getPromptTokens().longValue() : null;
            Long outTokens = usage != null && usage.getCompletionTokens() != null ? usage.getCompletionTokens().longValue() : null;
            Long totalTokens = usage != null && usage.getTotalTokens() != null ? usage.getTotalTokens().longValue() : null;
            String reqId = chatResponse != null && chatResponse.getMetadata() != null
                    ? chatResponse.getMetadata().getId()
                    : null;

            return new LlmProviderResponse(
                    content,
                    null,
                    inTokens,
                    outTokens,
                    totalTokens,
                    totalTokens != null ? UsageSource.PROVIDER_REPORTED : UsageSource.UNAVAILABLE,
                    reqId,
                    toolSession != null ? toolSession.callsExecuted() : 0
            );
        });
    }
}
