package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.exception.InvalidLogEventException;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.time.Instant;

public class StackTraceValidator implements LogValidationRule {

    @Override
    public void validate(RawLogInput input, IngestionValidationLimits limits, Instant now) {
        if (input.stackTrace() != null && input.stackTrace().length() > limits.maxStackTraceLength()) {
            throw new InvalidLogEventException(
                    "STACK_TRACE_TOO_LARGE",
                    "stackTrace exceeds maximum length of " + limits.maxStackTraceLength() + " characters"
            );
        }
        checkLength(input.loggerName(), 255, "loggerName");
        checkLength(input.threadName(), 255, "threadName");
        checkLength(input.exceptionType(), 255, "exceptionType");
        checkLength(input.serviceVersion(), 100, "serviceVersion");
    }

    private void checkLength(String value, int max, String field) {
        if (value != null && value.trim().length() > max) {
            throw new InvalidLogEventException(
                    "FIELD_TOO_LONG",
                    field + " exceeds maximum length of " + max + " characters"
            );
        }
    }
}
