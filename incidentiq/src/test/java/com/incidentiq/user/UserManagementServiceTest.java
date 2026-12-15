package com.incidentiq.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.user.application.port.out.UserRepositoryPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.application.result.UserProfileResult;
import com.incidentiq.user.application.result.UserSummaryResult;
import com.incidentiq.user.application.usecase.UserManagementService;
import com.incidentiq.user.domain.exception.UserNotFoundException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.Role;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserManagementServiceTest {

    @Test
    void returnsCurrentUserProfileAndEnforcesPaginationBoundsAndIdentityLookup() {
        UserRepositoryPort repo = mock(UserRepositoryPort.class);
        UserManagementService service = new UserManagementService(repo);
        Instant now = Instant.parse("2026-12-07T10:00:00Z");
        User user = User.reconstitute(
                UserId.generate(), "Ada", "Lovelace", Email.of("ada@incidentiq.dev"),
                "$argon2id$hash", UserStatus.ACTIVE, Set.of(Role.USER),
                now, now, now, 0L
        );

        when(repo.findById(user.getId())).thenReturn(Optional.of(user));
        UserProfileResult profile = service.getCurrentUser(user.getId());
        assertThat(profile.email()).isEqualTo("ada@incidentiq.dev");
        assertThat(profile.firstName()).isEqualTo("Ada");

        UserId missingId = UserId.generate();
        when(repo.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getCurrentUser(missingId))
                .isInstanceOf(UserNotFoundException.class);

        when(repo.findAll(anyInt(), anyInt())).thenReturn(new PagedResponse<>(List.of(user), 0, 100, 1, 1, true, true));
        PagedResponse<UserSummaryResult> paged = service.listUsers(-2, 500);
        verify(repo).findAll(0, 100);
        assertThat(paged.content()).hasSize(1);

        when(repo.findAllByIds(List.of(user.getId().value()))).thenReturn(List.of(user));
        Map<UUID, UserIdentityView> identities = service.findIdentitiesByIds(List.of(user.getId().value()));
        assertThat(identities).containsKey(user.getId().value());
        assertThat(identities.get(user.getId().value()).firstName()).isEqualTo("Ada");
        assertThat(identities.get(user.getId().value()).lastName()).isEqualTo("Lovelace");
    }
}
