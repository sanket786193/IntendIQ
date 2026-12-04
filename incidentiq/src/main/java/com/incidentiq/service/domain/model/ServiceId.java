package com.incidentiq.service.domain.model;

import java.util.Objects;
import java.util.UUID;

public record ServiceId(UUID value) {

    public ServiceId {
        Objects.requireNonNull(value, "ServiceId value must not be null");
    }

    public static ServiceId generate() {
        return new ServiceId(UUID.randomUUID());
    }

    public static ServiceId of(UUID value) {
        return new ServiceId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
