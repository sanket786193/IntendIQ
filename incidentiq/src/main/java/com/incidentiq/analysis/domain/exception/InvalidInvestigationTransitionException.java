package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidInvestigationTransitionException extends AnalysisException {
    public InvalidInvestigationTransitionException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
