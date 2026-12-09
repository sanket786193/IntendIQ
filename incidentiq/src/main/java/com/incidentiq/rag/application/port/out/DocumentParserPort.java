package com.incidentiq.rag.application.port.out;

import java.util.Map;

public interface DocumentParserPort {

    ParsedDocument parse(String filename, String declaredContentType, byte[] rawBytes, long maxBytes, int maxChars);

    record ParsedDocument(
            String detectedFormat,
            String extractedText,
            Map<String, Object> extractedMetadata
    ) {
    }
}
