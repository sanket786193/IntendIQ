package com.incidentiq.auth.infrastructure.persistence.adapter;

import com.incidentiq.auth.application.port.out.RefreshTokenRepositoryPort;
import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import com.incidentiq.auth.infrastructure.persistence.mapper.RefreshTokenMapper;
import com.incidentiq.auth.infrastructure.persistence.repository.SpringDataRefreshTokenRepository;
import com.incidentiq.user.domain.model.UserId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenPersistenceAdapter implements RefreshTokenRepositoryPort {

    private final SpringDataRefreshTokenRepository repository;
    private final RefreshTokenMapper mapper;

    public RefreshTokenPersistenceAdapter(
            SpringDataRefreshTokenRepository repository,
            RefreshTokenMapper mapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public RefreshToken save(RefreshToken refreshToken) {
        RefreshTokenEntity entity = repository.findById(refreshToken.getId())
                .map(existing -> {
                    existing.setUsedAt(refreshToken.getUsedAt());
                    existing.setRevokedAt(refreshToken.getRevokedAt());
                    existing.setReplacedByTokenId(refreshToken.getReplacedByTokenId());
                    return existing;
                })
                .orElseGet(() -> mapper.toEntity(refreshToken));
        RefreshTokenEntity saved = repository.saveAndFlush(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
        return repository.findByTokenHashForUpdate(tokenHash).map(mapper::toDomain);
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(mapper::toDomain);
    }

    @Override
    public void revokeFamily(UUID familyId, Instant revokedAt) {
        repository.revokeFamily(familyId, revokedAt);
    }

    @Override
    public void revokeAllForUser(UserId userId, Instant revokedAt) {
        repository.revokeAllForUser(userId.value(), revokedAt);
    }
}
