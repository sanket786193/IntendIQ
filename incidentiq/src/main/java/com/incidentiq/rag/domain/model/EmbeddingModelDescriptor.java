package com.incidentiq.rag.domain.model;

public record EmbeddingModelDescriptor(
        EmbeddingProviderType provider,
        String modelName,
        int dimensions,
        String preprocessingVersion
) {
    public String modelKey() {
        return provider.name().toLowerCase(java.util.Locale.ROOT)
                + ":" + modelName
                + ":" + dimensions
                + ":" + preprocessingVersion;
    }
}
