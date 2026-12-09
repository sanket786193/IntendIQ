package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class RagAccessDeniedException extends RagException {
    public RagAccessDeniedException(String message) {
        super(ErrorCode.ACCESS_DENIED, message);
    }
}
