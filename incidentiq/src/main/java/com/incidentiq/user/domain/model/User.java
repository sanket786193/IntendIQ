package com.incidentiq.user.domain.model;

import com.incidentiq.user.domain.exception.AccountDisabledException;
import com.incidentiq.user.domain.exception.AccountLockedException;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * User domain aggregate enforcing account status invariants, immutable identity,
 * normalized email ownership, and safe default role assignment.
 */
public final class User {

    private final UserId id;
    private String firstName;
    private String lastName;
    private Email email;
    private String passwordHash;
    private UserStatus status;
    private final Set<Role> roles;
    private Instant lastLoginAt;
    private final Instant createdAt;
    private Instant updatedAt;
    private Long version;

    private User(
            UserId id,
            String firstName,
            String lastName,
            Email email,
            String passwordHash,
            UserStatus status,
            Set<Role> roles,
            Instant lastLoginAt,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = Objects.requireNonNull(id, "User id must not be null");
        this.firstName = validateName(firstName, "First name");
        this.lastName = validateName(lastName, "Last name");
        this.email = Objects.requireNonNull(email, "Email must not be null");
        this.passwordHash = requireNonBlank(passwordHash, "Password hash");
        this.status = Objects.requireNonNull(status, "User status must not be null");
        if (roles == null || roles.isEmpty()) {
            throw new IllegalArgumentException("User must have at least one role");
        }
        this.roles = Collections.unmodifiableSet(EnumSet.copyOf(roles));
        this.lastLoginAt = lastLoginAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.version = version == null ? 0L : version;
    }

    /**
     * Registers a new standard user with {@link UserStatus#ACTIVE} and only {@link Role#USER}.
     */
    public static User register(
            String firstName,
            String lastName,
            Email email,
            String passwordHash,
            Instant now
    ) {
        return new User(
                UserId.generate(),
                firstName,
                lastName,
                email,
                passwordHash,
                UserStatus.ACTIVE,
                EnumSet.of(Role.USER),
                null,
                now,
                now,
                0L
        );
    }

    public static User reconstitute(
            UserId id,
            String firstName,
            String lastName,
            Email email,
            String passwordHash,
            UserStatus status,
            Set<Role> roles,
            Instant lastLoginAt,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        return new User(
                id, firstName, lastName, email, passwordHash,
                status, roles, lastLoginAt, createdAt, updatedAt, version
        );
    }

    /**
     * Enforces that disabled or locked accounts cannot authenticate or refresh tokens.
     */
    public void ensureCanAuthenticate() {
        if (status == UserStatus.DISABLED) {
            throw new AccountDisabledException("Account is disabled");
        }
        if (status == UserStatus.LOCKED) {
            throw new AccountLockedException("Account is locked");
        }
    }

    public void recordSuccessfulLogin(Instant now) {
        Objects.requireNonNull(now, "Login timestamp must not be null");
        ensureCanAuthenticate();
        this.lastLoginAt = now;
        this.updatedAt = now;
    }

    public void changePassword(String newPasswordHash, Instant now) {
        Objects.requireNonNull(now, "Password change timestamp must not be null");
        ensureCanAuthenticate();
        this.passwordHash = requireNonBlank(newPasswordHash, "New password hash");
        this.updatedAt = now;
    }

    public boolean hasRole(Role role) {
        return role != null && roles.contains(role);
    }

    public UserId getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public Email getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserStatus getStatus() {
        return status;
    }

    public Set<Role> getRoles() {
        return roles;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    private static String validateName(String value, String field) {
        String trimmed = requireNonBlank(value, field);
        if (trimmed.length() > 100) {
            throw new IllegalArgumentException(field + " must not exceed 100 characters");
        }
        return trimmed;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return "User{id=" + id + ", email=" + email + ", status=" + status + ", roles=" + roles + "}";
    }
}
