package com.incidentiq.service.infrastructure.persistence.repository;

import com.incidentiq.service.domain.model.CredentialStatus;
import com.incidentiq.service.infrastructure.persistence.entity.ServiceCredentialEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataServiceCredentialRepository extends JpaRepository<ServiceCredentialEntity, UUID> {

    long countByServiceIdAndStatus(UUID serviceId, CredentialStatus status);

    List<ServiceCredentialEntity> findByServiceIdOrderByCreatedAtDesc(UUID serviceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ServiceCredentialEntity c WHERE c.id = :id AND c.serviceId = :serviceId")
    Optional<ServiceCredentialEntity> findByIdAndServiceIdForUpdate(
            @Param("id") UUID id,
            @Param("serviceId") UUID serviceId
    );

    Optional<ServiceCredentialEntity> findByKeyIdentifier(String keyIdentifier);

    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE ServiceCredentialEntity c
            SET c.lastUsedAt = :now
            WHERE c.id = :id AND (c.lastUsedAt IS NULL OR c.lastUsedAt < :threshold)
            """)
    int touchLastUsedIfOlderThan(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("threshold") Instant threshold
    );
}
