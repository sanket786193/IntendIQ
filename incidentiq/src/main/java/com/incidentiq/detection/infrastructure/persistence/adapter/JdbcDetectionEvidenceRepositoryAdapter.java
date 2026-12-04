package com.incidentiq.detection.infrastructure.persistence.adapter;

import com.incidentiq.detection.application.port.out.DetectionEvidenceRepositoryPort;
import com.incidentiq.detection.domain.model.DetectionEvidence;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcDetectionEvidenceRepositoryAdapter implements DetectionEvidenceRepositoryPort {

    private final JdbcTemplate jdbcTemplate;

    public JdbcDetectionEvidenceRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insertBoundedIfAbsent(DetectionEvidence e, int maxEvidencePerCandidate) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM detection_evidence WHERE candidate_id = ?",
                Long.class,
                e.candidateId()
        );
        if (count != null && count >= maxEvidencePerCandidate) {
            return;
        }
        jdbcTemplate.update(
                """
                INSERT INTO detection_evidence (
                    id, candidate_id, source_log_id, source_event_id, evidence_type,
                    sanitized_summary, occurred_at, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (candidate_id, source_log_id) DO NOTHING
                """,
                e.id(), e.candidateId(), e.sourceLogId(), e.sourceEventId(), e.evidenceType(),
                e.sanitizedSummary(),
                OffsetDateTime.ofInstant(e.occurredAt(), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(e.createdAt(), ZoneOffset.UTC)
        );
    }

    @Override
    public List<DetectionEvidence> findByCandidateId(UUID candidateId, int limit) {
        return jdbcTemplate.query(
                """
                SELECT id, candidate_id, source_log_id, source_event_id, evidence_type,
                       sanitized_summary, occurred_at, created_at
                FROM detection_evidence
                WHERE candidate_id = ?
                ORDER BY occurred_at DESC, created_at DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new DetectionEvidence(
                        rs.getObject("id", UUID.class),
                        rs.getObject("candidate_id", UUID.class),
                        rs.getObject("source_log_id", UUID.class),
                        rs.getString("source_event_id"),
                        rs.getString("evidence_type"),
                        rs.getString("sanitized_summary"),
                        rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant()
                ),
                candidateId,
                limit
        );
    }
}
