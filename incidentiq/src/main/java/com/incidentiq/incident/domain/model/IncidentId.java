package com.incidentiq.incident.domain.model;

import java.util.Objects;
import java.util.UUID;

public record IncidentId(UUID value) {

    public IncidentId {
        Objects.requireNonNull(value, "IncidentId value must not be null");
    }

    public static IncidentId random() {
        return new IncidentId(UUID.randomUUID());
    }

    public static IncidentId of(UUID value) {
        return new IncidentId(value);
    }
}
