package com.incidentiq.user.infrastructure.persistence.mapper;

import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.Role;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.infrastructure.persistence.entity.RoleEntity;
import com.incidentiq.user.infrastructure.persistence.entity.UserEntity;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public User toDomain(UserEntity entity) {
        Set<Role> roles = entity.getUserRoles().stream()
                .map(ur -> Role.valueOf(ur.getRole().getName()))
                .collect(Collectors.toSet());

        return User.reconstitute(
                UserId.of(entity.getId()),
                entity.getFirstName(),
                entity.getLastName(),
                Email.of(entity.getEmail()),
                entity.getPasswordHash(),
                entity.getStatus(),
                roles,
                entity.getLastLoginAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion()
        );
    }

    public UserEntity toNewEntity(User user, Map<Role, RoleEntity> roleEntities, Instant assignedAt) {
        UserEntity entity = new UserEntity(
                user.getId().value(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail().value(),
                user.getPasswordHash(),
                user.getStatus(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
        for (Role role : user.getRoles()) {
            RoleEntity roleEntity = roleEntities.get(role);
            if (roleEntity == null) {
                throw new IllegalStateException("Role not found in database: " + role.name());
            }
            entity.addRole(roleEntity, assignedAt);
        }
        return entity;
    }
}
