package com.incidentiq.project.infrastructure.persistence.adapter;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.port.out.ProjectRepositoryPort;
import com.incidentiq.project.application.query.ListProjectsQuery;
import com.incidentiq.project.application.result.ProjectResult;
import com.incidentiq.project.domain.exception.DuplicateProjectException;
import com.incidentiq.project.domain.exception.InvalidProjectInputException;
import com.incidentiq.project.domain.exception.ProjectNotFoundException;
import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectEntity;
import com.incidentiq.project.infrastructure.persistence.mapper.ProjectMapper;
import com.incidentiq.project.infrastructure.persistence.repository.ProjectWithRoleProjection;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectRepository;
import jakarta.persistence.EntityManager;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
public class ProjectPersistenceAdapter implements ProjectRepositoryPort {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "updatedAt", "name");

    private final SpringDataProjectRepository repository;
    private final ProjectMapper mapper;
    private final EntityManager entityManager;

    public ProjectPersistenceAdapter(
            SpringDataProjectRepository repository,
            ProjectMapper mapper,
            EntityManager entityManager
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    public boolean existsBySlug(String slug) {
        return repository.existsBySlug(slug);
    }

    @Override
    public Project saveNew(Project project) {
        ProjectEntity entity = mapper.toNewEntity(project);
        try {
            entityManager.persist(entity);
            entityManager.flush();
            return mapper.toDomain(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateProjectException("A project with slug '" + project.getSlug() + "' already exists");
        }
    }

    @Override
    public Project update(Project project) {
        ProjectEntity entity = repository.findById(project.getId().value())
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));
        entity.setName(project.getName());
        entity.setDescription(project.getDescription());
        entity.setStatus(project.getStatus());
        entity.setUpdatedAt(project.getUpdatedAt());
        entity.setArchivedAt(project.getArchivedAt());
        ProjectEntity saved = repository.saveAndFlush(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<Project> findById(ProjectId projectId) {
        return repository.findById(projectId.value()).map(mapper::toDomain);
    }

    @Override
    public Optional<Project> findByIdForUpdate(ProjectId projectId) {
        return repository.findByIdForUpdate(projectId.value()).map(mapper::toDomain);
    }

    @Override
    public PagedResponse<ProjectResult> findAccessibleProjects(ListProjectsQuery query) {
        Pageable pageable = buildPageable(query);
        String searchPattern = buildSearchPattern(query.search());
        Page<ProjectWithRoleProjection> page = query.status() == null
                ? repository.findAccessibleProjects(query.actingUserId(), searchPattern, pageable)
                : repository.findAccessibleProjectsByStatus(
                        query.actingUserId(), query.status(), searchPattern, pageable
                );

        Page<ProjectResult> mapped = page.map(p -> new ProjectResult(
                p.id(), p.name(), p.slug(), p.description(),
                p.status(), p.currentUserRole(), p.createdAt(), p.updatedAt(), p.archivedAt()
        ));
        return PagedResponse.from(mapped);
    }

    private Pageable buildPageable(ListProjectsQuery query) {
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(Math.max(1, query.size()), MAX_PAGE_SIZE);
        String sortField = (query.sortBy() == null || query.sortBy().isBlank())
                ? "createdAt"
                : query.sortBy().trim();
        if (!ALLOWED_SORT_FIELDS.contains(sortField)) {
            throw new InvalidProjectInputException("Unsupported sort field: " + sortField);
        }
        Sort.Direction direction = "asc".equalsIgnoreCase(query.sortDirection())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return PageRequest.of(safePage, safeSize, Sort.by(direction, sortField));
    }

    private String buildSearchPattern(String search) {
        if (search == null || search.isBlank()) {
            return "%";
        }
        String escaped = search.trim()
                .toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
