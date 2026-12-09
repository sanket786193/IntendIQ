package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class IndexingJobNotFoundException extends RagException {
    public IndexingJobNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
