package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class AnalysisNotFoundException extends AnalysisException {
    public AnalysisNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
