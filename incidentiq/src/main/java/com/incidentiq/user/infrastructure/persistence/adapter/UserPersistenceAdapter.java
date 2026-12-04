package com.incidentiq.user.infrastructure.persistence.adapter;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.user.application.port.out.UserRepositoryPort;
import com.incidentiq.user.domain.exception.DuplicateEmailException;
import com.incidentiq.user.domain.exception.UserNotFoundException;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.Role;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.infrastructure.persistence.entity.RoleEntity;
import com.incidentiq.user.infrastructure.persistence.entity.UserEntity;
import com.incidentiq.user.infrastructure.persistence.mapper.UserMapper;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataRoleRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
public class UserPersistenceAdapter implements UserRepositoryPort {

    private final SpringDataUserRepository userRepository;
    private final SpringDataRoleRepository roleRepository;
    private final UserMapper mapper;
    private final EntityManager entityManager;

    public UserPersistenceAdapter(
            SpringDataUserRepository userRepository,
            SpringDataRoleRepository roleRepository,
            UserMapper mapper,
            EntityManager entityManager
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    public boolean existsByEmail(Email email) {
        return userRepository.existsByEmail(email.value());
    }

    @Override
    public Optional<User> findByEmail(Email email) {
        return userRepository.findByEmail(email.value()).map(mapper::toDomain);
    }

    @Override
    public Optional<User> findById(UserId userId) {
        return userRepository.findById(userId.value()).map(mapper::toDomain);
    }

    @Override
    public List<User> findAllByIds(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return userRepository.findAllByIdIn(ids).stream().map(mapper::toDomain).toList();
    }

    @Override
    public User saveNew(User user) {
        Map<Role, RoleEntity> roleMap = new EnumMap<>(Role.class);
        for (Role role : user.getRoles()) {
            RoleEntity roleEntity = roleRepository.findByName(role.name())
                    .orElseThrow(() -> new IllegalStateException("Required role missing in DB: " + role.name()));
            roleMap.put(role, roleEntity);
        }

        UserEntity entity = mapper.toNewEntity(user, roleMap, user.getCreatedAt());
        try {
            entityManager.persist(entity);
            entityManager.flush();
            return mapper.toDomain(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException("Unable to register account with the provided email");
        }
    }

    @Override
    public User update(User user) {
        UserEntity entity = userRepository.findById(user.getId().value())
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        entity.setPasswordHash(user.getPasswordHash());
        entity.setStatus(user.getStatus());
        entity.setLastLoginAt(user.getLastLoginAt());
        entity.setUpdatedAt(user.getUpdatedAt());
        UserEntity saved = userRepository.saveAndFlush(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public PagedResponse<User> findAll(int page, int size) {
        Page<User> mapped = userRepository
                .findAll(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(mapper::toDomain);
        return PagedResponse.from(mapped);
    }
}
