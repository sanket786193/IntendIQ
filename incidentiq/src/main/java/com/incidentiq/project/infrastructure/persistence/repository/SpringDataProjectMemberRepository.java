package com.incidentiq.project.infrastructure.persistence.repository;

import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectMemberEntity;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectMemberId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataProjectMemberRepository extends JpaRepository<ProjectMemberEntity, ProjectMemberId> {

    List<ProjectMemberEntity> findByIdProjectIdOrderByJoinedAtAsc(UUID projectId);

    long countByIdProjectIdAndRole(UUID projectId, ProjectRole role);

    void deleteByIdProjectIdAndIdUserId(UUID projectId, UUID userId);

    @Modifying
    @Query("DELETE FROM ProjectMemberEntity m WHERE m.id.projectId = :projectId")
    int deleteAllByProjectId(@Param("projectId") UUID projectId);
}
