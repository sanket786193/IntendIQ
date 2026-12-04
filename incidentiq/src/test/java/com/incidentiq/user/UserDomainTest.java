package com.incidentiq.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.user.domain.exception.AccountDisabledException;
import com.incidentiq.user.domain.exception.AccountLockedException;
import com.incidentiq.user.domain.exception.InvalidEmailException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.Role;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UserDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Test
    void emailNormalizesWhitespaceAndCase() {
        Email email = Email.of("  John.Doe+ops@Example.COM ");
        assertThat(email.value()).isEqualTo("john.doe+ops@example.com");
    }

    @Test
    void invalidEmailIsRejected() {
        assertThatThrownBy(() -> Email.of("not-an-email"))
                .isInstanceOf(InvalidEmailException.class);
        assertThatThrownBy(() -> Email.of("   "))
                .isInstanceOf(InvalidEmailException.class);
    }

    @Test
    void registeredUserReceivesOnlyDefaultUserRoleAndActiveStatus() {
        User user = User.register("Jane", "Doe", Email.of("jane@example.com"), "$argon2id$hash", NOW);

        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getRoles()).containsExactly(Role.USER);
        assertThat(user.hasRole(Role.ADMIN)).isFalse();
        assertThat(user.toString()).doesNotContain("$argon2id$hash");
    }

    @Test
    void disabledAndLockedUsersCannotAuthenticate() {
        User disabled = User.reconstitute(
                UserId.generate(), "A", "B", Email.of("a@example.com"), "hash",
                UserStatus.DISABLED, Set.of(Role.USER), null, NOW, NOW, 0L
        );
        assertThatThrownBy(disabled::ensureCanAuthenticate)
                .isInstanceOf(AccountDisabledException.class);

        User locked = User.reconstitute(
                UserId.generate(), "A", "B", Email.of("b@example.com"), "hash",
                UserStatus.LOCKED, Set.of(Role.USER), null, NOW, NOW, 0L
        );
        assertThatThrownBy(locked::ensureCanAuthenticate)
                .isInstanceOf(AccountLockedException.class);
    }

    @Test
    void recordLoginAndChangePasswordUpdateState() {
        User user = User.register("Jane", "Doe", Email.of("jane@example.com"), "old-hash", NOW);
        Instant loginTime = NOW.plusSeconds(60);
        user.recordSuccessfulLogin(loginTime);
        assertThat(user.getLastLoginAt()).isEqualTo(loginTime);

        Instant changeTime = NOW.plusSeconds(120);
        user.changePassword("new-hash", changeTime);
        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        assertThat(user.getUpdatedAt()).isEqualTo(changeTime);
    }
}
