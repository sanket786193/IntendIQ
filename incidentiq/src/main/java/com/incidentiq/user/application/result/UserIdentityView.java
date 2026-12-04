package com.incidentiq.user.application.result;

import com.incidentiq.user.domain.model.UserStatus;
import java.util.UUID;

/**
 * Minimal, credential-free user identity projection exposed across module boundaries.
 */
public record UserIdentityView(
        UUID id,
        String firstName,
        String lastName,
        String email,
        UserStatus status
) {
}
