package com.incidentiq.project.infrastructure.persistence.repository;

import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataProjectRepository extends JpaRepository<ProjectEntity, UUID> {

    boolean existsBySlug(String slug);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProjectEntity p WHERE p.id = :id")
    Optional<ProjectEntity> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT new com.incidentiq.project.infrastructure.persistence.repository.ProjectWithRoleProjection(
                p.id, p.name, p.slug, p.description, p.status, m.role, p.createdAt, p.updatedAt, p.archivedAt
            )
            FROM ProjectEntity p
            JOIN ProjectMemberEntity m ON m.id.projectId = p.id
            WHERE m.id.userId = :userId
              AND LOWER(p.name) LIKE :searchPattern ESCAPE '\\'
            """)
    Page<ProjectWithRoleProjection> findAccessibleProjects(
            @Param("userId") UUID userId,
            @Param("searchPattern") String searchPattern,
            Pageable pageable
    );

    @Query("""
            SELECT new com.incidentiq.project.infrastructure.persistence.repository.ProjectWithRoleProjection(
                p.id, p.name, p.slug, p.description, p.status, m.role, p.createdAt, p.updatedAt, p.archivedAt
            )
            FROM ProjectEntity p
            JOIN ProjectMemberEntity m ON m.id.projectId = p.id
            WHERE m.id.userId = :userId
              AND p.status = :status
              AND LOWER(p.name) LIKE :searchPattern ESCAPE '\\'
            """)
    Page<ProjectWithRoleProjection> findAccessibleProjectsByStatus(
            @Param("userId") UUID userId,
            @Param("status") ProjectStatus status,
            @Param("searchPattern") String searchPattern,
            Pageable pageable
    );
}
