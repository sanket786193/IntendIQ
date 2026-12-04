package com.incidentiq.auth.infrastructure.web.dto.response;

import com.incidentiq.auth.application.result.RegisteredUserResult;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record RegisterResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        UserStatus status,
        Set<String> roles,
        Instant createdAt
) {
    public static RegisterResponse from(RegisteredUserResult result) {
        return new RegisterResponse(
                result.id(),
                result.firstName(),
                result.lastName(),
                result.email(),
                result.status(),
                result.roles(),
                result.createdAt()
        );
    }
}
