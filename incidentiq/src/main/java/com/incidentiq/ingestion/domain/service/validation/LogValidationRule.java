package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.time.Instant;

public interface LogValidationRule {

    void validate(RawLogInput input, IngestionValidationLimits limits, Instant now);
}
