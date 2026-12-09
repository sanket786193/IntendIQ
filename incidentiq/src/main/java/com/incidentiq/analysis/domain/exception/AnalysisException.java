package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public abstract class AnalysisException extends IncidentIqException {

    protected AnalysisException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    protected AnalysisException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
