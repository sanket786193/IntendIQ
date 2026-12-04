package com.incidentiq.service.infrastructure.persistence.repository;

import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.infrastructure.persistence.entity.MonitoredServiceEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataMonitoredServiceRepository extends
        JpaRepository<MonitoredServiceEntity, UUID>,
        JpaSpecificationExecutor<MonitoredServiceEntity> {

    boolean existsByProjectIdAndSlugAndEnvironment(UUID projectId, String slug, ServiceEnvironment environment);

    boolean existsByIdAndProjectId(UUID id, UUID projectId);

    List<MonitoredServiceEntity> findAllByProjectIdAndIdIn(UUID projectId, Collection<UUID> ids);

    Optional<MonitoredServiceEntity> findByIdAndProjectId(UUID id, UUID projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM MonitoredServiceEntity s WHERE s.id = :id AND s.projectId = :projectId")
    Optional<MonitoredServiceEntity> findByIdAndProjectIdForUpdate(
            @Param("id") UUID id,
            @Param("projectId") UUID projectId
    );
}
