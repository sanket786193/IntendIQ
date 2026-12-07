package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidAnalysisInputException extends AnalysisException {
    public InvalidAnalysisInputException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
