package com.incidentiq.rag.application.chunking;

import com.incidentiq.rag.domain.model.ChunkingMode;
import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ChunkingStrategy {

    List<DocumentChunk> chunk(
            KnowledgeDocument document,
            UUID documentVersionId,
            int revision,
            String sanitizedContent,
            ChunkingMode mode,
            int targetTokens,
            int overlapTokens,
            int maxChunkTokens,
            int maxChunksPerDocument,
            Instant now
    );
}
