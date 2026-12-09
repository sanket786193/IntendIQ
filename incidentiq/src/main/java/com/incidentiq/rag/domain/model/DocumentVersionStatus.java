package com.incidentiq.rag.domain.model;

public enum DocumentVersionStatus {
    PENDING,
    INDEXING,
    INDEXED,
    FAILED,
    SUPERSEDED,
    DELETED
}
