package com.incidentiq.messaging.application.handler;

import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Deterministic registry mapping {@code (eventType, schemaVersion)} pairs to handlers.
 * Rejects unsupported event schemas cleanly and prevents ambiguous duplicate registrations.
 */
@Component
public class EventHandlerRegistry {

    private final List<EventHandler<?>> handlers;

    public EventHandlerRegistry(List<EventHandler<?>> handlers) {
        this.handlers = List.copyOf(handlers);
    }

    public EventHandler<?> resolve(String eventType, int schemaVersion) {
        List<EventHandler<?>> matches = handlers.stream()
                .filter(handler -> handler.supports(eventType, schemaVersion))
                .toList();

        if (matches.isEmpty()) {
            throw new UnsupportedEventSchemaException(eventType, schemaVersion);
        }
        if (matches.size() > 1) {
            throw new IllegalStateException(
                    "Ambiguous event handlers registered for eventType=" + eventType + ", schemaVersion=" + schemaVersion
            );
        }
        return matches.getFirst();
    }
}
