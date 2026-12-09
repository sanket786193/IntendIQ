package com.incidentiq.analysis.infrastructure.ai.mapper;

import com.incidentiq.analysis.application.port.out.StructuredOutputCodecPort;
import com.incidentiq.analysis.application.result.StructuredAiOutput;
import com.incidentiq.analysis.domain.exception.AiResponseValidationException;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Component
public class JacksonStructuredOutputCodecAdapter implements StructuredOutputCodecPort {

    private final ObjectMapper objectMapper;
    private final BeanOutputConverter<StructuredAiOutput> converter;

    public JacksonStructuredOutputCodecAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        JsonMapper jsonMapper = (objectMapper instanceof JsonMapper jm) ? jm : JsonMapper.builder().build();
        this.converter = new BeanOutputConverter<>(StructuredAiOutput.class, jsonMapper);
    }

    public String jsonSchema() {
        return converter.getJsonSchema();
    }

    @Override
    public String schemaFormatInstructions() {
        return converter.getFormat();
    }

    @Override
    public StructuredAiOutput parse(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new AiResponseValidationException("EMPTY_RESPONSE", "AI response JSON was blank");
        }
        try {
            return converter.convert(rawJson);
        } catch (RuntimeException ex) {
            throw new AiResponseValidationException("MALFORMED_JSON", "Failed to parse structured AI JSON: " + ex.getMessage());
        }
    }

    @Override
    public String serialize(StructuredAiOutput output) {
        try {
            return objectMapper.writeValueAsString(output);
        } catch (JacksonException ex) {
            throw new AiResponseValidationException("SERIALIZATION_ERROR", "Failed to serialize structured AI output");
        }
    }
}
