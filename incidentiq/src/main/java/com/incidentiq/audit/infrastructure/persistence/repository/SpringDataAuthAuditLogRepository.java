package com.incidentiq.audit.infrastructure.persistence.repository;

import com.incidentiq.audit.infrastructure.persistence.entity.AuthAuditLogEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataAuthAuditLogRepository extends JpaRepository<AuthAuditLogEntity, UUID> {
}
