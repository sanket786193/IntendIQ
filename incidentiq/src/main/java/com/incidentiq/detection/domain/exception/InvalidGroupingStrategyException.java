package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidGroupingStrategyException extends DetectionException {
    public InvalidGroupingStrategyException(String message) {
        super(ErrorCode.VALIDATION_ERROR, "INVALID_GROUPING_STRATEGY", message);
    }
}
