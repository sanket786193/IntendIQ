package com.incidentiq.project.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Strongly typed identifier for a {@link Project} aggregate.
 */
public record ProjectId(UUID value) {

    public ProjectId {
        Objects.requireNonNull(value, "ProjectId value must not be null");
    }

    public static ProjectId generate() {
        return new ProjectId(UUID.randomUUID());
    }

    public static ProjectId of(UUID value) {
        return new ProjectId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
