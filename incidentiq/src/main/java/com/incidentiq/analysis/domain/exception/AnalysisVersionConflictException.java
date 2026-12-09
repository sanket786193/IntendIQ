package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class AnalysisVersionConflictException extends AnalysisException {
    public AnalysisVersionConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
