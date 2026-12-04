package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public abstract class DetectionException extends IncidentIqException {

    private final String machineCode;

    protected DetectionException(ErrorCode errorCode, String machineCode, String message) {
        super(errorCode, message);
        this.machineCode = machineCode;
    }

    protected DetectionException(ErrorCode errorCode, String machineCode, String message, Throwable cause) {
        super(errorCode, message, cause);
        this.machineCode = machineCode;
    }

    public String getMachineCode() {
        return machineCode;
    }
}
