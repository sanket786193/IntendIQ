package com.incidentiq.user.infrastructure.persistence.repository;

import com.incidentiq.user.infrastructure.persistence.entity.UserEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataUserRepository extends JpaRepository<UserEntity, UUID> {

    boolean existsByEmail(String email);

    @EntityGraph(attributePaths = {"userRoles", "userRoles.role"})
    Optional<UserEntity> findByEmail(String email);

    @Override
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role"})
    Optional<UserEntity> findById(UUID id);

    @EntityGraph(attributePaths = {"userRoles", "userRoles.role"})
    List<UserEntity> findAllByIdIn(Collection<UUID> ids);

    @Override
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role"})
    Page<UserEntity> findAll(Pageable pageable);
}
