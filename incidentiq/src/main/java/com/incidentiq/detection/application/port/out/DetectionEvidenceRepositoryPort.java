package com.incidentiq.detection.application.port.out;

import com.incidentiq.detection.domain.model.DetectionEvidence;
import java.util.List;
import java.util.UUID;

public interface DetectionEvidenceRepositoryPort {

    void insertBoundedIfAbsent(DetectionEvidence evidence, int maxEvidencePerCandidate);

    List<DetectionEvidence> findByCandidateId(UUID candidateId, int limit);
}
