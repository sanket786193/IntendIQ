package com.incidentiq.user.application.port.in;

import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import java.util.Optional;

/**
 * Explicit public cross-module facade exposed by {@code user} for {@code auth}
 * so {@code auth} never accesses {@code user} persistence internals directly.
 */
public interface UserAccountManagementPort {

    boolean existsByEmail(Email email);

    Optional<User> findByEmail(Email email);

    Optional<User> findById(UserId userId);

    User registerNewUser(User user);

    User updateUser(User user);
}
