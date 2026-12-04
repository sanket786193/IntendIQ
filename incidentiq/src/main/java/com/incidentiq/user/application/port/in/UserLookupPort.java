package com.incidentiq.user.application.port.in;

import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.UserId;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only public port exposed by {@code user} for cross-module user resolution
 * (e.g., {@code project} membership lookup) without exposing password hashes or repositories.
 */
public interface UserLookupPort {

    Optional<UserIdentityView> findIdentityByEmail(Email email);

    Optional<UserIdentityView> findIdentityById(UserId userId);

    Map<UUID, UserIdentityView> findIdentitiesByIds(Collection<UUID> userIds);
}
