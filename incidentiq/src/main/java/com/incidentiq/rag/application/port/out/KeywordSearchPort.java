package com.incidentiq.rag.application.port.out;

import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.SearchResult;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface KeywordSearchPort {

    List<SearchResult> keywordSearch(
            UUID projectId,
            String queryText,
            UUID serviceId,
            String environment,
            Set<DocumentType> documentTypes,
            int candidateLimit
    );
}
