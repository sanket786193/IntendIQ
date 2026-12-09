package com.incidentiq.rag.domain.model;

public enum DocumentStatus {
    PENDING,
    INDEXING,
    INDEXED,
    FAILED,
    STALE,
    DELETED
}
