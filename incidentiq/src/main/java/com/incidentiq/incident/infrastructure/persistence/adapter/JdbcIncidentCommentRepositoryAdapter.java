package com.incidentiq.incident.infrastructure.persistence.adapter;

import com.incidentiq.incident.application.port.out.IncidentCommentRepositoryPort;
import com.incidentiq.incident.domain.exception.IncidentVersionConflictException;
import com.incidentiq.incident.domain.model.IncidentComment;
import com.incidentiq.incident.domain.model.IncidentCommentType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcIncidentCommentRepositoryAdapter implements IncidentCommentRepositoryPort {

    private final JdbcTemplate jdbcTemplate;

    public JdbcIncidentCommentRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public IncidentComment saveNew(IncidentComment c) {
        jdbcTemplate.update(
                """
                INSERT INTO incident_comments (
                    id, incident_id, author_id, comment_type, content, edited,
                    created_at, updated_at, deleted_at, version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                c.id(), c.incidentId(), c.authorId(), c.commentType().name(), c.content(),
                c.edited(), toUtc(c.createdAt()), toUtc(c.updatedAt()), toUtc(c.deletedAt()), c.version()
        );
        return c;
    }

    @Override
    public Optional<IncidentComment> findByIdAndIncidentId(UUID commentId, UUID incidentId) {
        String sql = """
                SELECT id, incident_id, author_id, comment_type, content, edited,
                       created_at, updated_at, deleted_at, version
                FROM incident_comments
                WHERE id = ? AND incident_id = ?
                """;
        return jdbcTemplate.query(sql, this::mapRow, commentId, incidentId).stream().findFirst();
    }

    @Override
    public IncidentComment update(IncidentComment c) {
        List<Long> updatedVersions = jdbcTemplate.query(
                """
                UPDATE incident_comments
                SET content = ?,
                    edited = ?,
                    updated_at = ?,
                    deleted_at = ?,
                    version = version + 1
                WHERE id = ?
                  AND incident_id = ?
                  AND version = ?
                RETURNING version
                """,
                (rs, rowNum) -> rs.getLong("version"),
                c.content(), c.edited(), toUtc(c.updatedAt()), toUtc(c.deletedAt()),
                c.id(), c.incidentId(), c.version()
        );
        if (updatedVersions.isEmpty()) {
            throw new IncidentVersionConflictException("Comment was modified concurrently");
        }
        return new IncidentComment(
                c.id(), c.incidentId(), c.authorId(), c.commentType(), c.content(),
                c.edited(), c.createdAt(), c.updatedAt(), c.deletedAt(), updatedVersions.getFirst()
        );
    }

    @Override
    public List<IncidentComment> findByIncidentId(UUID incidentId, int page, int size) {
        String sql = """
                SELECT id, incident_id, author_id, comment_type, content, edited,
                       created_at, updated_at, deleted_at, version
                FROM incident_comments
                WHERE incident_id = ?
                ORDER BY created_at ASC, id ASC
                LIMIT ? OFFSET ?
                """;
        return jdbcTemplate.query(sql, this::mapRow, incidentId, size, (long) page * size);
    }

    @Override
    public long countByIncidentId(UUID incidentId) {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM incident_comments WHERE incident_id = ?",
                Long.class,
                incidentId
        );
        return cnt != null ? cnt : 0L;
    }

    private IncidentComment mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new IncidentComment(
                rs.getObject("id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                rs.getObject("author_id", UUID.class),
                IncidentCommentType.valueOf(rs.getString("comment_type")),
                rs.getString("content"),
                rs.getBoolean("edited"),
                toInstant(rs, "created_at"),
                toInstant(rs, "updated_at"),
                toInstant(rs, "deleted_at"),
                rs.getLong("version")
        );
    }

    private OffsetDateTime toUtc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private Instant toInstant(ResultSet rs, String col) throws SQLException {
        OffsetDateTime odt = rs.getObject(col, OffsetDateTime.class);
        return odt != null ? odt.toInstant() : null;
    }
}
