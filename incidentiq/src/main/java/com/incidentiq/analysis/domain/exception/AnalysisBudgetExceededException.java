package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class AnalysisBudgetExceededException extends AnalysisException {
    public AnalysisBudgetExceededException(String message) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED, message);
    }
}
