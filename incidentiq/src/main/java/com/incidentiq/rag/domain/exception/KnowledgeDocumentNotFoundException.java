package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class KnowledgeDocumentNotFoundException extends RagException {
    public KnowledgeDocumentNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
