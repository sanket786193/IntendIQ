package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class RagVersionConflictException extends RagException {
    public RagVersionConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
