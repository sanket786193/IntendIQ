package com.incidentiq.analysis.infrastructure.config;

import com.incidentiq.analysis.application.port.out.HistoricalContextPort;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Phase 08 placeholder for Phase 09 pgvector RAG historical context retrieval.
 * Intentionally returns empty without generating synthetic vector matches.
 */
@Component
@ConditionalOnMissingBean(HistoricalContextPort.class)
public class NoOpHistoricalContextAdapter implements HistoricalContextPort {

    @Override
    public List<HistoricalIncidentMatch> findSimilarHistoricalIncidents(
            UUID projectId,
            UUID serviceId,
            String fingerprint,
            int maxMatches
    ) {
        return List.of();
    }
}
