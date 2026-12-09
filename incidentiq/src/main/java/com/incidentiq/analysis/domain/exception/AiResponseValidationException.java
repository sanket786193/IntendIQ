package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class AiResponseValidationException extends AnalysisException {

    private final String failureCode;

    public AiResponseValidationException(String failureCode, String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
        this.failureCode = failureCode != null ? failureCode : "INVALID_AI_RESPONSE";
    }

    public String getFailureCode() {
        return failureCode;
    }
}
