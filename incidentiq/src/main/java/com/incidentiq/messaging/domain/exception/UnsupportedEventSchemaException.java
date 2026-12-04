package com.incidentiq.messaging.domain.exception;

public class UnsupportedEventSchemaException extends NonRetryableEventException {

    public UnsupportedEventSchemaException(String eventType, int schemaVersion) {
        super("UNSUPPORTED_EVENT_SCHEMA",
                "Unsupported event schema: eventType=" + eventType + ", schemaVersion=" + schemaVersion);
    }
}
