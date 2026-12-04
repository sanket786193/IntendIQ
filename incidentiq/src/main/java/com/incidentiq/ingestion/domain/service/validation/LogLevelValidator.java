package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.model.LogLevel;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.time.Instant;

public class LogLevelValidator implements LogValidationRule {

    @Override
    public void validate(RawLogInput input, IngestionValidationLimits limits, Instant now) {
        LogLevel.fromString(input.level());
    }
}
