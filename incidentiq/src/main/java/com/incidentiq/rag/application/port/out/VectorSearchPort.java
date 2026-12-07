package com.incidentiq.rag.application.port.out;

import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.SearchResult;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface VectorSearchPort {

    List<SearchResult> semanticSearch(
            UUID projectId,
            float[] queryEmbedding,
            EmbeddingModelDescriptor model,
            UUID serviceId,
            String environment,
            Set<DocumentType> documentTypes,
            int candidateLimit
    );
}
