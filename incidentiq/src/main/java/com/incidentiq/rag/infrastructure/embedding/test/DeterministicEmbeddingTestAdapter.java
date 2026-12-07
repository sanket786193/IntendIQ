package com.incidentiq.rag.infrastructure.embedding.test;

import com.incidentiq.rag.application.port.out.EmbeddingProviderPort;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.domain.exception.EmbeddingProviderException;
import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.infrastructure.embedding.config.EmbeddingResilienceGuard;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Deterministic semantic-feature-hashing embedding adapter restricted strictly to {@code @Profile("test")}.
 * Generates L2-normalized vectors of exact configured dimensions so similar domain tokens cluster in
 * cosine space during automated pgvector integration tests without external API calls.
 */
@Component
@Profile("test")
public class DeterministicEmbeddingTestAdapter implements EmbeddingProviderPort {

    public enum SimulationMode {
        NORMAL,
        RETRYABLE_FAILURE,
        PERMANENT_FAILURE,
        TIMEOUT,
        DIMENSION_MISMATCH,
        NON_FINITE_VECTOR
    }

    private final RagConfigPort config;
    private final AtomicReference<SimulationMode> mode = new AtomicReference<>(SimulationMode.NORMAL);

    public DeterministicEmbeddingTestAdapter(RagConfigPort config) {
        this.config = config;
    }

    public void setMode(SimulationMode simulationMode) {
        this.mode.set(simulationMode != null ? simulationMode : SimulationMode.NORMAL);
    }

    public void reset() {
        this.mode.set(SimulationMode.NORMAL);
    }

    @Override
    public boolean supports(EmbeddingProviderType providerType) {
        return providerType == EmbeddingProviderType.TEST;
    }

    @Override
    public EmbeddingModelDescriptor describeModel() {
        return new EmbeddingModelDescriptor(
                EmbeddingProviderType.TEST,
                "deterministic-hash-v1",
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
        SimulationMode current = mode.get();
        switch (current) {
            case RETRYABLE_FAILURE -> throw new EmbeddingProviderException(
                    "EMBEDDING_UNAVAILABLE", "Simulated temporary embedding outage", true, Duration.ofMillis(100), null
            );
            case PERMANENT_FAILURE -> throw new EmbeddingProviderException(
                    "EMBEDDING_AUTH_ERROR", "Simulated permanent embedding auth rejection", false, null, null
            );
            case TIMEOUT -> throw new EmbeddingProviderException(
                    "EMBEDDING_TIMEOUT", "Simulated embedding timeout", true, null, null
            );
            case DIMENSION_MISMATCH -> {
                float[] bad = new float[config.embeddingDimensions() + 5];
                bad[0] = 1.0f;
                EmbeddingResilienceGuard.validateVector(bad, config.embeddingDimensions());
            }
            case NON_FINITE_VECTOR -> {
                float[] nanVec = new float[config.embeddingDimensions()];
                nanVec[0] = Float.NaN;
                EmbeddingResilienceGuard.validateVector(nanVec, config.embeddingDimensions());
            }
            default -> {}
        }

        int dims = config.embeddingDimensions();
        return texts.stream()
                .map(text -> {
                    float[] vec = encodeDeterministic(text, dims);
                    EmbeddingResilienceGuard.validateVector(vec, dims);
                    long estTok = text == null ? 1L : Math.max(1L, text.length() / 4L);
                    return new EmbeddingResult(vec, estTok, "ESTIMATED");
                })
                .toList();
    }

    public static float[] encodeDeterministic(String rawText, int dims) {
        float[] v = new float[dims];
        String text = rawText == null ? "" : rawText.toLowerCase(Locale.ROOT);
        String[] tokens = text.split("[^a-z0-9_]+");
        for (String token : tokens) {
            if (token.isBlank()) {
                continue;
            }
            // Also include normalized root stems so related technical terms share dimensions
            addTokenWeight(v, token, dims, 2.0f);
            if (token.length() >= 5) {
                addTokenWeight(v, token.substring(0, 5), dims, 1.0f);
            }
        }
        v[0] += 0.01f; // Guarantees non-zero norm even for empty/symbol strings
        double normSq = 0.0d;
        for (float f : v) {
            normSq += (double) f * (double) f;
        }
        float norm = (float) Math.sqrt(normSq);
        for (int i = 0; i < dims; i++) {
            v[i] = v[i] / norm;
        }
        return v;
    }

    private static void addTokenWeight(float[] v, String token, int dims, float weight) {
        int h = token.hashCode();
        int idx1 = Math.floorMod(h, dims);
        int idx2 = Math.floorMod(h * 31 + 17, dims);
        v[idx1] += weight;
        v[idx2] += ((h & 1) == 0 ? 0.5f : -0.5f) * weight;
    }
}
