package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public abstract class RagException extends IncidentIqException {

    protected RagException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    protected RagException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
