package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class AnalysisAccessDeniedException extends AnalysisException {
    public AnalysisAccessDeniedException(String message) {
        super(ErrorCode.ACCESS_DENIED, message);
    }
}
