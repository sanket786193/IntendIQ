package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvestigationJobNotFoundException extends AnalysisException {
    public InvestigationJobNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
