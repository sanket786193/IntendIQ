package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidRagInputException extends RagException {
    public InvalidRagInputException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
