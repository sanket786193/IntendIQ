package com.incidentiq.ingestion.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import com.incidentiq.common.exception.IncidentIqException;

public class InvalidLogEventException extends IncidentIqException {

    private final String machineCode;

    public InvalidLogEventException(String machineCode, String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
        this.machineCode = machineCode;
    }

    public String getMachineCode() {
        return machineCode;
    }
}
