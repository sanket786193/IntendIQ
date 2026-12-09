package com.incidentiq.analysis.infrastructure.ai.ollama;

import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.application.port.out.LlmProviderPort;
import com.incidentiq.analysis.domain.exception.LlmProviderException;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.UsageSource;
import com.incidentiq.analysis.infrastructure.ai.mapper.JacksonStructuredOutputCodecAdapter;
import com.incidentiq.analysis.infrastructure.ai.tool.IncidentInvestigationTools;
import com.incidentiq.analysis.infrastructure.ai.tool.IncidentInvestigationTools.ToolSession;
import com.incidentiq.analysis.infrastructure.resilience.ProviderResilienceGuard;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OllamaProviderAdapter implements LlmProviderPort {

    private final AnalysisConfigPort config;
    private final ProviderResilienceGuard resilienceGuard;
    private final JacksonStructuredOutputCodecAdapter codec;
    private final IncidentInvestigationTools tools;

    public OllamaProviderAdapter(
            AnalysisConfigPort config,
            ProviderResilienceGuard resilienceGuard,
            JacksonStructuredOutputCodecAdapter codec,
            IncidentInvestigationTools tools
    ) {
        this.config = config;
        this.resilienceGuard = resilienceGuard;
        this.codec = codec;
        this.tools = tools;
    }

    @Override
    public boolean supports(LlmProvider provider) {
        return provider == LlmProvider.OLLAMA;
    }

    @Override
    public LlmProviderResponse investigate(LlmProviderRequest request) {
        if (config.ollamaBaseUrl() == null || config.ollamaBaseUrl().isBlank()) {
            throw new LlmProviderException("INVALID_CONFIGURATION", "OLLAMA_BASE_URL is blank", false, null, null);
        }

        String modelName = request.modelName() != null && !request.modelName().isBlank()
                ? request.modelName()
                : config.ollamaModel();

        return resilienceGuard.execute(LlmProvider.OLLAMA, request.timeout(), () -> {
            SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
            rf.setConnectTimeout((int) Math.min(10_000L, request.timeout().toMillis()));
            rf.setReadTimeout((int) Math.min(Integer.MAX_VALUE, request.timeout().toMillis()));

            OllamaApi ollamaApi = OllamaApi.builder()
                    .baseUrl(config.ollamaBaseUrl())
                    .restClientBuilder(RestClient.builder().requestFactory(rf))
                    .build();

            OllamaChatOptions.Builder optionsBuilder = OllamaChatOptions.builder()
                    .model(modelName)
                    .numPredict(request.maxOutputTokens())
                    .numCtx(config.maxInputTokens())
                    .temperature(0.1)
                    .format("json")
                    .outputSchema(codec.jsonSchema());

            ToolSession toolSession = null;
            if (request.toolsEnabled() && request.maxToolCalls() > 0) {
                toolSession = tools.createScopedTools(
                        request.projectId(), request.incidentId(), request.maxToolCalls()
                );
                optionsBuilder.toolCallbacks(toolSession.callbacks());
            }

            OllamaChatModel chatModel = OllamaChatModel.builder()
                    .ollamaApi(ollamaApi)
                    .options(optionsBuilder.build())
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
