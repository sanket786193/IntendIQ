package com.incidentiq.user.application.port.out;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound persistence port for {@link User} aggregates.
 */
public interface UserRepositoryPort {

    boolean existsByEmail(Email email);

    Optional<User> findByEmail(Email email);

    Optional<User> findById(UserId userId);

    List<User> findAllByIds(Collection<UUID> ids);

    User saveNew(User user);

    User update(User user);

    PagedResponse<User> findAll(int page, int size);
}
