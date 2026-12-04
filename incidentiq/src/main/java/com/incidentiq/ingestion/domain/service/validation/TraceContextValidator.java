package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.model.CorrelationId;
import com.incidentiq.ingestion.domain.model.SpanId;
import com.incidentiq.ingestion.domain.model.TraceId;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.time.Instant;

public class TraceContextValidator implements LogValidationRule {

    @Override
    public void validate(RawLogInput input, IngestionValidationLimits limits, Instant now) {
        TraceId.ofNullable(input.traceId());
        SpanId.ofNullable(input.spanId());
        CorrelationId.ofNullable(input.correlationId());
    }
}
