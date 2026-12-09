package com.incidentiq.rag.infrastructure.embedding.ollama;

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
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import org.springframework.ai.ollama.management.ModelManagementOptions;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OllamaEmbeddingAdapter implements EmbeddingProviderPort {

    private final RagConfigPort config;
    private final EmbeddingResilienceGuard guard;

    public OllamaEmbeddingAdapter(RagConfigPort config, EmbeddingResilienceGuard guard) {
        this.config = config;
        this.guard = guard;
    }

    @Override
    public boolean supports(EmbeddingProviderType providerType) {
        return providerType == EmbeddingProviderType.OLLAMA;
    }

    @Override
    public EmbeddingModelDescriptor describeModel() {
        return new EmbeddingModelDescriptor(
                EmbeddingProviderType.OLLAMA,
                config.ollamaEmbeddingModel(),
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
        if (config.ollamaBaseUrl() == null || config.ollamaBaseUrl().isBlank()) {
            throw new EmbeddingProviderException("INVALID_CONFIGURATION", "OLLAMA_BASE_URL is blank", false, null, null);
        }
        int expectedDim = config.embeddingDimensions();
        String modelName = config.ollamaEmbeddingModel();

        return guard.execute(EmbeddingProviderType.OLLAMA, config.embeddingTimeout(), () -> {
            SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
            rf.setConnectTimeout((int) Math.min(10_000L, config.embeddingTimeout().toMillis()));
            rf.setReadTimeout((int) Math.min(Integer.MAX_VALUE, config.embeddingTimeout().toMillis()));

            OllamaApi api = OllamaApi.builder()
                    .baseUrl(config.ollamaBaseUrl())
                    .restClientBuilder(RestClient.builder().requestFactory(rf))
                    .build();

            OllamaEmbeddingOptions options = OllamaEmbeddingOptions.builder()
                    .model(modelName)
                    .truncate(true)
                    .build();

            OllamaEmbeddingModel model = OllamaEmbeddingModel.builder()
                    .ollamaApi(api)
                    .options(options)
                    .observationRegistry(ObservationRegistry.NOOP)
                    .modelManagementOptions(ModelManagementOptions.defaults())
                    .build();

            EmbeddingResponse response = model.call(new EmbeddingRequest(texts, options));
            List<Embedding> results = response != null ? response.getResults() : List.of();
            if (results.size() != texts.size()) {
                throw new EmbeddingProviderException(
                        "EMBEDDING_COUNT_MISMATCH",
                        "Requested " + texts.size() + " embeddings from Ollama but received " + results.size(),
                        true, null, null
                );
            }

            Long promptTokens = (response.getMetadata() != null && response.getMetadata().getUsage() != null
                    && response.getMetadata().getUsage().getPromptTokens() != null)
                    ? response.getMetadata().getUsage().getPromptTokens().longValue()
                    : null;
            String usageSource = promptTokens != null ? "PROVIDER_REPORTED" : "UNAVAILABLE";

            List<EmbeddingResult> mapped = new ArrayList<>(results.size());
            for (int i = 0; i < results.size(); i++) {
                float[] vec = results.get(i).getOutput();
                EmbeddingResilienceGuard.validateVector(vec, expectedDim);
                mapped.add(new EmbeddingResult(vec, i == 0 ? promptTokens : 0L, usageSource));
            }
            return List.copyOf(mapped);
        });
    }
}
