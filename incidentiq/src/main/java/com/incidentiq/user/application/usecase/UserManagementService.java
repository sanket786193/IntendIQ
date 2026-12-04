package com.incidentiq.user.application.usecase;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.user.application.port.in.GetCurrentUserUseCase;
import com.incidentiq.user.application.port.in.ListUsersUseCase;
import com.incidentiq.user.application.port.in.UserAccountManagementPort;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.port.out.UserRepositoryPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.application.result.UserProfileResult;
import com.incidentiq.user.application.result.UserSummaryResult;
import com.incidentiq.user.domain.exception.UserNotFoundException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service implementing user profile queries, admin listing,
 * and cross-module account persistence facade.
 */
@Service
public class UserManagementService implements
        GetCurrentUserUseCase,
        ListUsersUseCase,
        UserAccountManagementPort,
        UserLookupPort {

    private static final int MAX_PAGE_SIZE = 100;
    private final UserRepositoryPort userRepository;

    public UserManagementService(UserRepositoryPort userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResult getCurrentUser(UserId userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Authenticated user not found"));
        return UserProfileResult.from(user);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PagedResponse<UserSummaryResult> listUsers(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        PagedResponse<User> usersPage = userRepository.findAll(safePage, safeSize);
        return new PagedResponse<>(
                usersPage.content().stream().map(UserSummaryResult::from).toList(),
                usersPage.page(),
                usersPage.size(),
                usersPage.totalElements(),
                usersPage.totalPages(),
                usersPage.first(),
                usersPage.last()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByEmail(Email email) {
        return userRepository.existsByEmail(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByEmail(Email email) {
        return userRepository.findByEmail(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(UserId userId) {
        return userRepository.findById(userId);
    }

    @Override
    @Transactional
    public User registerNewUser(User user) {
        return userRepository.saveNew(user);
    }

    @Override
    @Transactional
    public User updateUser(User user) {
        return userRepository.update(user);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserIdentityView> findIdentityByEmail(Email email) {
        return userRepository.findByEmail(email).map(this::toIdentityView);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserIdentityView> findIdentityById(UserId userId) {
        return userRepository.findById(userId).map(this::toIdentityView);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, UserIdentityView> findIdentitiesByIds(Collection<UUID> userIds) {
        return userRepository.findAllByIds(userIds).stream()
                .map(this::toIdentityView)
                .collect(Collectors.toMap(UserIdentityView::id, Function.identity()));
    }

    private UserIdentityView toIdentityView(User user) {
        return new UserIdentityView(
                user.getId().value(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail().value(),
                user.getStatus()
        );
    }
}
