package com.incidentiq.project.infrastructure.persistence.adapter;

import com.incidentiq.project.application.port.out.ProjectMemberRepositoryPort;
import com.incidentiq.project.domain.exception.DuplicateProjectMemberException;
import com.incidentiq.project.domain.exception.ProjectMemberNotFoundException;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectMemberEntity;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectMemberId;
import com.incidentiq.project.infrastructure.persistence.mapper.ProjectMapper;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectMemberRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
public class ProjectMemberPersistenceAdapter implements ProjectMemberRepositoryPort {

    private final SpringDataProjectMemberRepository repository;
    private final ProjectMapper mapper;
    private final EntityManager entityManager;

    public ProjectMemberPersistenceAdapter(
            SpringDataProjectMemberRepository repository,
            ProjectMapper mapper,
            EntityManager entityManager
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<ProjectMember> findByProjectIdAndUserId(ProjectId projectId, UUID userId) {
        return repository.findById(new ProjectMemberId(projectId.value(), userId))
                .map(mapper::toDomain);
    }

    @Override
    public List<ProjectMember> findAllByProjectId(ProjectId projectId) {
        return repository.findByIdProjectIdOrderByJoinedAtAsc(projectId.value())
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public long countOwnersByProjectId(ProjectId projectId) {
        return repository.countByIdProjectIdAndRole(projectId.value(), ProjectRole.OWNER);
    }

    @Override
    public ProjectMember saveNew(ProjectMember member) {
        ProjectMemberEntity entity = mapper.toEntity(member);
        try {
            entityManager.persist(entity);
            entityManager.flush();
            return mapper.toDomain(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateProjectMemberException("User is already a member of this project");
        }
    }

    @Override
    public ProjectMember update(ProjectMember member) {
        ProjectMemberEntity entity = repository.findById(
                        new ProjectMemberId(member.getProjectId().value(), member.getUserId()))
                .orElseThrow(() -> new ProjectMemberNotFoundException("Project member not found"));
        entity.setRole(member.getRole());
        entity.setAssignedBy(member.getAssignedBy());
        entity.setUpdatedAt(member.getUpdatedAt());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public void deleteByProjectIdAndUserId(ProjectId projectId, UUID userId) {
        repository.deleteByIdProjectIdAndIdUserId(projectId.value(), userId);
        entityManager.flush();
    }

    @Override
    public int deleteAllByProjectId(ProjectId projectId) {
        int deleted = repository.deleteAllByProjectId(projectId.value());
        entityManager.flush();
        return deleted;
    }
}
