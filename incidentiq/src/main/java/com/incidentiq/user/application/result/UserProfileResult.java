package com.incidentiq.user.application.result;

import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Authenticated user's own profile read model (excludes password hashes).
 */
public record UserProfileResult(
        UUID id,
        String firstName,
        String lastName,
        String email,
        UserStatus status,
        Set<String> roles,
        Instant lastLoginAt,
        Instant createdAt
) {
    public static UserProfileResult from(User user) {
        return new UserProfileResult(
                user.getId().value(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail().value(),
                user.getStatus(),
                user.getRoles().stream().map(Enum::name).collect(Collectors.toUnmodifiableSet()),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }
}
