package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DocumentParsingException extends RagException {
    public DocumentParsingException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }

    public DocumentParsingException(String message, Throwable cause) {
        super(ErrorCode.VALIDATION_ERROR, message, cause);
    }
}
