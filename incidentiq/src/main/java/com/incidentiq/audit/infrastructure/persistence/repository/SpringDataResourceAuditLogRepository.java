package com.incidentiq.audit.infrastructure.persistence.repository;

import com.incidentiq.audit.infrastructure.persistence.entity.ResourceAuditLogEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataResourceAuditLogRepository extends JpaRepository<ResourceAuditLogEntity, UUID> {

    Page<ResourceAuditLogEntity> findByProjectId(UUID projectId, Pageable pageable);
}
