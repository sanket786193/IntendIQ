package com.incidentiq.auth.infrastructure.persistence.mapper;

import com.incidentiq.auth.domain.model.RefreshToken;
import com.incidentiq.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import com.incidentiq.user.domain.model.UserId;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenMapper {

    public RefreshToken toDomain(RefreshTokenEntity entity) {
        return RefreshToken.reconstitute(
                entity.getId(),
                UserId.of(entity.getUserId()),
                entity.getTokenHash(),
                entity.getFamilyId(),
                entity.getExpiresAt(),
                entity.getCreatedAt(),
                entity.getUsedAt(),
                entity.getRevokedAt(),
                entity.getReplacedByTokenId()
        );
    }

    public RefreshTokenEntity toEntity(RefreshToken token) {
        return new RefreshTokenEntity(
                token.getId(),
                token.getUserId().value(),
                token.getTokenHash(),
                token.getFamilyId(),
                token.getExpiresAt(),
                token.getCreatedAt(),
                token.getUsedAt(),
                token.getRevokedAt(),
                token.getReplacedByTokenId()
        );
    }
}
