package com.incidentiq.service.infrastructure.persistence.adapter;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.service.application.port.out.ServiceRepositoryPort;
import com.incidentiq.service.application.query.ListServicesQuery;
import com.incidentiq.service.domain.exception.DuplicateServiceException;
import com.incidentiq.service.domain.exception.InvalidServiceInputException;
import com.incidentiq.service.domain.exception.ServiceNotFoundException;
import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.domain.model.ServiceId;
import com.incidentiq.service.infrastructure.persistence.entity.MonitoredServiceEntity;
import com.incidentiq.service.infrastructure.persistence.mapper.ServiceMapper;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataMonitoredServiceRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class ServicePersistenceAdapter implements ServiceRepositoryPort {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "updatedAt", "name", "environment");

    private final SpringDataMonitoredServiceRepository repository;
    private final ServiceMapper mapper;
    private final EntityManager entityManager;

    public ServicePersistenceAdapter(
            SpringDataMonitoredServiceRepository repository,
            ServiceMapper mapper,
            EntityManager entityManager
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    public boolean existsByProjectAndSlugAndEnvironment(
            UUID projectId, String slug, ServiceEnvironment environment
    ) {
        return repository.existsByProjectIdAndSlugAndEnvironment(projectId, slug, environment);
    }

    @Override
    public boolean existsByIdAndProjectId(UUID serviceId, UUID projectId) {
        return repository.existsByIdAndProjectId(serviceId, projectId);
    }

    @Override
    public Map<UUID, String> findNamesByProjectIdAndIdIn(UUID projectId, Collection<UUID> serviceIds) {
        if (serviceIds == null || serviceIds.isEmpty()) {
            return Map.of();
        }
        return repository.findAllByProjectIdAndIdIn(projectId, serviceIds).stream()
                .collect(Collectors.toMap(MonitoredServiceEntity::getId, MonitoredServiceEntity::getName));
    }

    @Override
    public MonitoredService saveNew(MonitoredService service) {
        MonitoredServiceEntity entity = mapper.toNewEntity(service);
        try {
            entityManager.persist(entity);
            entityManager.flush();
            return mapper.toDomain(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateServiceException(
                    "Service '" + service.getSlug() + "' already exists in environment " + service.getEnvironment()
            );
        }
    }

    @Override
    public MonitoredService update(MonitoredService service) {
        MonitoredServiceEntity entity = repository.findByIdAndProjectId(service.getId().value(), service.getProjectId())
                .orElseThrow(() -> new ServiceNotFoundException("Service not found"));
        entity.setName(service.getName());
        entity.setDescription(service.getDescription());
        entity.setTechnologyStack(service.getTechnologyStack());
        entity.setServiceVersion(service.getServiceVersion());
        entity.setStatus(service.getStatus());
        entity.setUpdatedAt(service.getUpdatedAt());
        entity.setArchivedAt(service.getArchivedAt());
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public Optional<MonitoredService> findById(ServiceId serviceId) {
        return repository.findById(serviceId.value()).map(mapper::toDomain);
    }

    @Override
    public Optional<MonitoredService> findByIdAndProjectId(ServiceId serviceId, UUID projectId) {
        return repository.findByIdAndProjectId(serviceId.value(), projectId).map(mapper::toDomain);
    }

    @Override
    public Optional<MonitoredService> findByIdAndProjectIdForUpdate(ServiceId serviceId, UUID projectId) {
        return repository.findByIdAndProjectIdForUpdate(serviceId.value(), projectId).map(mapper::toDomain);
    }

    @Override
    public PagedResponse<MonitoredService> findByProject(ListServicesQuery query) {
        Pageable pageable = buildPageable(query);
        Specification<MonitoredServiceEntity> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("projectId"), query.projectId()));
            if (query.environment() != null) {
                predicates.add(cb.equal(root.get("environment"), query.environment()));
            }
            if (query.status() != null) {
                predicates.add(cb.equal(root.get("status"), query.status()));
            }
            if (query.search() != null && !query.search().isBlank()) {
                String escaped = query.search().trim()
                        .toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_");
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + escaped + "%", '\\'));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<MonitoredService> page = repository.findAll(spec, pageable).map(mapper::toDomain);
        return PagedResponse.from(page);
    }

    private Pageable buildPageable(ListServicesQuery query) {
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(Math.max(1, query.size()), MAX_PAGE_SIZE);
        String sortField = (query.sortBy() == null || query.sortBy().isBlank())
                ? "createdAt"
                : query.sortBy().trim();
        if (!ALLOWED_SORT_FIELDS.contains(sortField)) {
            throw new InvalidServiceInputException("Unsupported sort field: " + sortField);
        }
        Sort.Direction direction = "asc".equalsIgnoreCase(query.sortDirection())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return PageRequest.of(safePage, safeSize, Sort.by(direction, sortField));
    }
}
