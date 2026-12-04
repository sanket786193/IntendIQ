package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class UnsupportedRuleTypeException extends DetectionException {
    public UnsupportedRuleTypeException(String message) {
        super(ErrorCode.VALIDATION_ERROR, "UNSUPPORTED_RULE_TYPE", message);
    }
}
