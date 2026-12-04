package com.incidentiq.user.infrastructure.web.dto.response;

import com.incidentiq.user.application.result.UserProfileResult;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        UserStatus status,
        Set<String> roles,
        Instant lastLoginAt,
        Instant createdAt
) {
    public static UserProfileResponse from(UserProfileResult result) {
        return new UserProfileResponse(
                result.id(),
                result.firstName(),
                result.lastName(),
                result.email(),
                result.status(),
                result.roles(),
                result.lastLoginAt(),
                result.createdAt()
        );
    }
}
