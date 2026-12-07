package com.incidentiq.analysis.application.port.out;

import com.incidentiq.analysis.application.result.StructuredAiOutput;

/**
 * Outbound port implemented in infrastructure using Spring AI {@code BeanOutputConverter}
 * and Jackson 3 without coupling application services to framework converter types.
 */
public interface StructuredOutputCodecPort {

    String schemaFormatInstructions();

    StructuredAiOutput parse(String rawJson);

    String serialize(StructuredAiOutput output);
}
