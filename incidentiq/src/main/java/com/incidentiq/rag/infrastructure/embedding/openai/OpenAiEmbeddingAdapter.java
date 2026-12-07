package com.incidentiq.rag.infrastructure.embedding.openai;

import com.incidentiq.rag.application.port.out.EmbeddingProviderPort;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.domain.exception.EmbeddingProviderException;
import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.infrastructure.embedding.config.EmbeddingResilienceGuard;
import io.micrometer.observation.ObservationRegistry;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.stereotype.Component;

@Component
public class OpenAiEmbeddingAdapter implements EmbeddingProviderPort {

    private final RagConfigPort config;
    private final EmbeddingResilienceGuard guard;

    public OpenAiEmbeddingAdapter(RagConfigPort config, EmbeddingResilienceGuard guard) {
        this.config = config;
        this.guard = guard;
    }

    @Override
    public boolean supports(EmbeddingProviderType providerType) {
        return providerType == EmbeddingProviderType.OPENAI;
    }

    @Override
    public EmbeddingModelDescriptor describeModel() {
        return new EmbeddingModelDescriptor(
                EmbeddingProviderType.OPENAI,
                config.openAiEmbeddingModel(),
                config.embeddingDimensions(),
                config.preprocessingVersion()
        );
    }

    @Override
    public EmbeddingResult embed(String text) {
        return embedBatch(List.of(text)).getFirst();
    }

    @Override
    public List<EmbeddingResult> embedBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        if (config.openAiApiKey() == null || config.openAiApiKey().isBlank()) {
            throw new EmbeddingProviderException("EMBEDDING_AUTH_ERROR", "OPENAI_API_KEY is not configured", false, null, null);
        }
        int expectedDim = config.embeddingDimensions();
        String modelName = config.openAiEmbeddingModel();

        return guard.execute(EmbeddingProviderType.OPENAI, config.embeddingTimeout(), () -> {
            OpenAiEmbeddingOptions options = OpenAiEmbeddingOptions.builder()
                    .apiKey(config.openAiApiKey())
                    .baseUrl(config.openAiBaseUrl())
                    .model(modelName)
                    .dimensions(expectedDim)
                    .timeout(config.embeddingTimeout())
                    .maxRetries(0)
                    .build();

            OpenAiEmbeddingModel model = OpenAiEmbeddingModel.builder()
                    .options(options)
                    .observationRegistry(ObservationRegistry.NOOP)
                    .build();

            EmbeddingResponse response = model.call(new EmbeddingRequest(texts, options));
            List<Embedding> results = response != null ? response.getResults() : List.of();
            if (results.size() != texts.size()) {
                throw new EmbeddingProviderException(
                        "EMBEDDING_COUNT_MISMATCH",
                        "Requested " + texts.size() + " embeddings but received " + results.size(),
                        true, null, null
                );
            }

            Long promptTokens = (response.getMetadata() != null && response.getMetadata().getUsage() != null
                    && response.getMetadata().getUsage().getPromptTokens() != null)
                    ? response.getMetadata().getUsage().getPromptTokens().longValue()
                    : null;
            String usageSource = promptTokens != null ? "PROVIDER_REPORTED" : "UNAVAILABLE";
            Long perItemTokens = promptTokens != null ? Math.max(1L, promptTokens / texts.size()) : null;

            List<EmbeddingResult> mapped = new ArrayList<>(results.size());
            for (int i = 0; i < results.size(); i++) {
                float[] vec = results.get(i).getOutput();
                EmbeddingResilienceGuard.validateVector(vec, expectedDim);
                mapped.add(new EmbeddingResult(vec, i == 0 ? promptTokens : 0L, usageSource));
            }
            if (perItemTokens == null) {
                return mapped;
            }
            return List.copyOf(mapped);
        });
    }
}
