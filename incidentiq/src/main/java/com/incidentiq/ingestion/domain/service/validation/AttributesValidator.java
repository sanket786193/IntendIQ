package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.exception.InvalidLogEventException;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public class AttributesValidator implements LogValidationRule {

    @Override
    public void validate(RawLogInput input, IngestionValidationLimits limits, Instant now) {
        Map<String, Object> attributes = input.attributes();
        if (attributes == null || attributes.isEmpty()) {
            return;
        }
        int[] keyCount = new int[1];
        int[] approxBytes = new int[1];
        validateMap(attributes, 1, limits, keyCount, approxBytes);
        if (approxBytes[0] > limits.maxAttributesBytes()) {
            throw new InvalidLogEventException(
                    "ATTRIBUTES_TOO_LARGE",
                    "Serialized attributes exceed maximum size of " + limits.maxAttributesBytes() + " bytes"
            );
        }
    }

    private void validateMap(
            Map<?, ?> map,
            int depth,
            IngestionValidationLimits limits,
            int[] keyCount,
            int[] approxBytes
    ) {
        if (depth > limits.maxAttributeDepth()) {
            throw new InvalidLogEventException(
                    "ATTRIBUTES_DEPTH_EXCEEDED",
                    "Attributes exceed maximum nesting depth of " + limits.maxAttributeDepth()
            );
        }
        approxBytes[0] += 2; // {}
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key) || key.isBlank()) {
                throw new InvalidLogEventException("INVALID_ATTRIBUTES", "Attribute keys must be non-blank strings");
            }
            keyCount[0]++;
            if (keyCount[0] > limits.maxAttributeCount()) {
                throw new InvalidLogEventException(
                        "ATTRIBUTES_COUNT_EXCEEDED",
                        "Attributes exceed maximum count of " + limits.maxAttributeCount()
                );
            }
            approxBytes[0] += key.getBytes(StandardCharsets.UTF_8).length + 4;
            validateValue(entry.getValue(), depth, limits, keyCount, approxBytes);
            if (approxBytes[0] > limits.maxAttributesBytes()) {
                throw new InvalidLogEventException(
                        "ATTRIBUTES_TOO_LARGE",
                        "Serialized attributes exceed maximum size of " + limits.maxAttributesBytes() + " bytes"
                );
            }
        }
    }

    private void validateValue(
            Object value,
            int depth,
            IngestionValidationLimits limits,
            int[] keyCount,
            int[] approxBytes
    ) {
        switch (value) {
            case null -> approxBytes[0] += 4;
            case String s -> approxBytes[0] += s.getBytes(StandardCharsets.UTF_8).length + 2;
            case Boolean ignored -> approxBytes[0] += 5;
            case Double d -> {
                if (!Double.isFinite(d)) {
                    throw new InvalidLogEventException("INVALID_ATTRIBUTES", "Numeric attributes must be finite");
                }
                approxBytes[0] += Double.toString(d).length();
            }
            case Float f -> {
                if (!Float.isFinite(f)) {
                    throw new InvalidLogEventException("INVALID_ATTRIBUTES", "Numeric attributes must be finite");
                }
                approxBytes[0] += Float.toString(f).length();
            }
            case Number n -> approxBytes[0] += n.toString().length();
            case Map<?, ?> nestedMap -> validateMap(nestedMap, depth + 1, limits, keyCount, approxBytes);
            case List<?> nestedList -> validateList(nestedList, depth + 1, limits, keyCount, approxBytes);
            default -> throw new InvalidLogEventException(
                    "INVALID_ATTRIBUTES",
                    "Unsupported attribute value type: " + value.getClass().getSimpleName()
            );
        }
    }

    private void validateList(
            List<?> list,
            int depth,
            IngestionValidationLimits limits,
            int[] keyCount,
            int[] approxBytes
    ) {
        if (depth > limits.maxAttributeDepth()) {
            throw new InvalidLogEventException(
                    "ATTRIBUTES_DEPTH_EXCEEDED",
                    "Attributes exceed maximum nesting depth of " + limits.maxAttributeDepth()
            );
        }
        approxBytes[0] += 2;
        for (Object item : list) {
            validateValue(item, depth, limits, keyCount, approxBytes);
            if (approxBytes[0] > limits.maxAttributesBytes()) {
                throw new InvalidLogEventException(
                        "ATTRIBUTES_TOO_LARGE",
                        "Serialized attributes exceed maximum size of " + limits.maxAttributesBytes() + " bytes"
                );
            }
        }
    }
}
