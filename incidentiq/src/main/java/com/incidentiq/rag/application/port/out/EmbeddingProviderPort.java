package com.incidentiq.rag.application.port.out;

import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import java.util.List;

public interface EmbeddingProviderPort {

    boolean supports(EmbeddingProviderType providerType);

    EmbeddingModelDescriptor describeModel();

    EmbeddingResult embed(String text);

    List<EmbeddingResult> embedBatch(List<String> texts);

    record EmbeddingResult(
            float[] vector,
            Long inputTokens,
            String usageSource
    ) {
    }
}
