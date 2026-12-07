package com.incidentiq.incident.application.usecase;

import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.detection.application.port.in.DetectionQueryPort;
import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.incident.application.port.in.ProcessDetectedIncidentUseCase;
import com.incidentiq.incident.application.port.in.RecordIncidentDetectionRecoveryUseCase;
import com.incidentiq.incident.application.port.out.IncidentConfigPort;
import com.incidentiq.incident.application.port.out.IncidentEvidenceRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentMetricsPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.model.ActorType;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentDetectionLink;
import com.incidentiq.incident.domain.model.IncidentEvidence;
import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentId;
import com.incidentiq.incident.domain.model.IncidentResponseCycle;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import com.incidentiq.incident.domain.service.IncidentTextSanitizer;
import com.incidentiq.incident.domain.service.IncidentTitleGenerator;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort.SanitizedEvidenceLog;
import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort.ServiceSummary;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional processor for incoming {@code INCIDENT_DETECTED} events and
 * detection-episode recovery signals. Enforces both Kafka-level idempotency
 * ({@code consumer_receipts}) and business-level episode deduplication via
 * database uniqueness constraints.
 */
@Service
public class AutomaticIncidentCreationService implements
        ProcessDetectedIncidentUseCase,
        RecordIncidentDetectionRecoveryUseCase {

    private static final Logger log = LoggerFactory.getLogger(AutomaticIncidentCreationService.class);
    private static final Duration MAX_FUTURE_EVENT_SKEW = Duration.ofMinutes(5);

    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final IncidentRepositoryPort incidentRepository;
    private final IncidentEvidenceRepositoryPort evidenceRepository;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final DetectionQueryPort detectionQueryPort;
    private final LogHistoryQueryPort logHistoryQueryPort;
    private final IncidentConfigPort config;
    private final IncidentMetricsPort metrics;
    private final IncidentSupportHelper support;
    private final Clock clock;

    public AutomaticIncidentCreationService(
            ConsumerReceiptRepositoryPort receiptRepository,
            IncidentRepositoryPort incidentRepository,
            IncidentEvidenceRepositoryPort evidenceRepository,
            ServiceDirectoryPort serviceDirectoryPort,
            DetectionQueryPort detectionQueryPort,
            LogHistoryQueryPort logHistoryQueryPort,
            IncidentConfigPort config,
            IncidentMetricsPort metrics,
            IncidentSupportHelper support,
            Clock clock
    ) {
        this.receiptRepository = receiptRepository;
        this.incidentRepository = incidentRepository;
        this.evidenceRepository = evidenceRepository;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.detectionQueryPort = detectionQueryPort;
        this.logHistoryQueryPort = logHistoryQueryPort;
        this.config = config;
        this.metrics = metrics;
        this.support = support;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ProcessingOutcome process(DetectedIncidentInput input, String topic, int partition, long offset) {
        long startNanos = System.nanoTime();
        try {
            Instant now = Instant.now(clock);
            if (input.detectedAt().isAfter(now.plus(MAX_FUTURE_EVENT_SKEW))) {
                throw new InvalidIncidentInputException("Detection timestamp exceeds allowed future skew");
            }

            if (input.kafkaEventId() != null) {
                boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
                        config.consumerGroupId(),
                        input.kafkaEventId(),
                        topic,
                        partition,
                        offset,
                        now
                ));
                if (!claimed) {
                    return ProcessingOutcome.DUPLICATE_EVENT;
                }
            }

            ServiceSummary service = serviceDirectoryPort.findServiceSummary(input.projectId(), input.serviceId())
                    .orElseThrow(() -> new InvalidIncidentInputException(
                            "Monitored service " + input.serviceId() + " does not belong to project " + input.projectId()
                    ));

            if (incidentRepository.findByPrimaryEpisodeId(input.episodeId()).isPresent()) {
                return ProcessingOutcome.EXISTING_EPISODE;
            }

            DetectionCandidateResult candidate = detectionQueryPort
                    .findCandidateById(input.projectId(), input.candidateId())
                    .orElse(null);

            String detectionReason = candidate != null && candidate.reason() != null
                    ? candidate.reason()
                    : ("Automated rule " + input.ruleType() + " threshold exceeded");
            Instant firstObservedAt = candidate != null && candidate.windowStart() != null
                    ? candidate.windowStart()
                    : input.detectedAt();
            IncidentSeverity severity = IncidentSeverity.fromString(input.severity());
            String reference = incidentRepository.nextIncidentReference(input.projectId());
            String title = IncidentTitleGenerator.generateTitle(
                    service.name(),
                    input.ruleType(),
                    detectionReason,
                    input.observedValue(),
                    input.threshold(),
                    input.windowSeconds()
            );

            Incident incident = Incident.createAutomatic(
                    IncidentId.random(),
                    input.projectId(),
                    input.serviceId(),
                    reference,
                    title,
                    detectionReason,
                    severity,
                    service.environment(),
                    input.candidateId(),
                    input.episodeId(),
                    input.fingerprint(),
                    input.ruleId(),
                    input.ruleType(),
                    input.observedValue(),
                    input.threshold(),
                    input.windowSeconds(),
                    firstObservedAt,
                    now
            );

            Incident persisted = incidentRepository.insertAutomaticIgnoringEpisodeConflict(incident);
            if (persisted == null) {
                // Concurrent consumer created the incident for this episode first
                return ProcessingOutcome.EXISTING_EPISODE;
            }

            UUID incidentId = persisted.getId().value();
            incidentRepository.linkDetectionEpisodeIfAbsent(new IncidentDetectionLink(
                    UUID.randomUUID(),
                    incidentId,
                    input.candidateId(),
                    input.episodeId(),
                    input.ruleId(),
                    input.ruleRevision(),
                    input.fingerprint(),
                    now
            ));

            incidentRepository.insertResponseCycle(new IncidentResponseCycle(
                    UUID.randomUUID(),
                    incidentId,
                    1,
                    now,
                    null,
                    null,
                    null
            ));

            attachDetectionEvidence(persisted, input, detectionReason, now);

            support.appendTimeline(
                    incidentId,
                    IncidentTimelineEventType.INCIDENT_CREATED,
                    ActorType.SYSTEM,
                    IncidentSupportHelper.SYSTEM_ACTOR_ID,
                    null,
                    IncidentStatus.OPEN,
                    "Incident " + reference + " automatically created from rule " + input.ruleType(),
                    Map.of(
                            "source", "AUTOMATIC",
                            "ruleType", input.ruleType(),
                            "severity", severity.name(),
                            "episodeId", input.episodeId().toString()
                    ),
                    "auto-create:" + input.episodeId(),
                    input.detectedAt(),
                    now
            );

            support.appendTimeline(
                    incidentId,
                    IncidentTimelineEventType.DETECTION_ASSOCIATED,
                    ActorType.SYSTEM,
                    IncidentSupportHelper.SYSTEM_ACTOR_ID,
                    IncidentStatus.OPEN,
                    IncidentStatus.OPEN,
                    "Associated detection candidate " + input.candidateId() + " (" + input.ruleType() + ")",
                    Map.of(
                            "candidateId", input.candidateId().toString(),
                            "episodeId", input.episodeId().toString(),
                            "observedValue", input.observedValue(),
                            "threshold", input.threshold()
                    ),
                    "detect-link:" + input.episodeId(),
                    input.detectedAt(),
                    now
            );

            support.publishOutboxLifecycleEvent(
                    "INCIDENT_CREATED",
                    persisted,
                    null,
                    null,
                    null,
                    null,
                    detectionReason,
                    input.kafkaEventId(),
                    now
            );

            support.recordAudit(
                    IncidentSupportHelper.SYSTEM_ACTOR_ID,
                    input.projectId(),
                    input.serviceId(),
                    ResourceAuditAction.INCIDENT_CREATED,
                    incidentId,
                    Map.of(
                            "source", "AUTOMATIC",
                            "reference", reference,
                            "episodeId", input.episodeId().toString(),
                            "severity", severity.name()
                    )
            );

            metrics.recordCreated("AUTOMATIC");
            log.info("Automatically created incident reference={} projectId={} serviceId={} episodeId={}",
                    reference, input.projectId(), input.serviceId(), input.episodeId());
            return ProcessingOutcome.CREATED;
        } finally {
            metrics.recordProcessingDuration(Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    @Override
    @Transactional
    public int recordDetectionRecovery(UUID projectId, UUID episodeId, String recoveryReason, Instant recoveredAt) {
        if (projectId == null || episodeId == null) {
            return 0;
        }
        Incident incident = incidentRepository.findByPrimaryEpisodeId(episodeId).orElse(null);
        if (incident == null || !projectId.equals(incident.getProjectId())) {
            return 0;
        }
        boolean updated = incident.recordDetectionRecovery(recoveredAt, recoveryReason);
        if (!updated) {
            return 0;
        }
        Instant now = Instant.now(clock);
        long expectedVersion = incident.getVersion();
        Incident saved = incidentRepository.updateWithExpectedVersion(incident, expectedVersion);

        // Explicitly preserves incident operational status (never silently closes on detection recovery)
        support.appendTimeline(
                saved.getId().value(),
                IncidentTimelineEventType.DETECTION_RECOVERED,
                ActorType.SYSTEM,
                IncidentSupportHelper.SYSTEM_ACTOR_ID,
                saved.getStatus(),
                saved.getStatus(),
                "Detection condition recovered (" + IncidentTextSanitizer.sanitizeAndBound(recoveryReason, 300)
                        + "); incident remains " + saved.getStatus() + " pending human verification",
                Map.of("episodeId", episodeId.toString(), "recoveredAt", recoveredAt.toString()),
                "detect-recovered:" + episodeId,
                recoveredAt,
                now
        );

        support.recordAudit(
                IncidentSupportHelper.SYSTEM_ACTOR_ID,
                saved.getProjectId(),
                saved.getServiceId(),
                ResourceAuditAction.INCIDENT_DETECTION_RECOVERED,
                saved.getId().value(),
                Map.of("episodeId", episodeId.toString(), "status", saved.getStatus().name())
        );
        return 1;
    }

    private void attachDetectionEvidence(
            Incident incident,
            DetectedIncidentInput input,
            String detectionReason,
            Instant now
    ) {
        int maxEvidence = config.maxEvidencePerIncident();
        int attached = 0;

        if (attached < maxEvidence) {
            evidenceRepository.saveIfAbsent(new IncidentEvidence(
                    UUID.randomUUID(),
                    incident.getId().value(),
                    IncidentEvidenceType.DETECTION_CANDIDATE,
                    input.candidateId().toString(),
                    IncidentTextSanitizer.sanitizeAndBound(detectionReason, 1000),
                    input.detectedAt(),
                    IncidentSupportHelper.SYSTEM_ACTOR_ID,
                    now
            ));
            attached++;
        }

        if (input.evidenceLogIds() != null && !input.evidenceLogIds().isEmpty() && attached < maxEvidence) {
            List<SanitizedEvidenceLog> logs = logHistoryQueryPort.findSanitizedLogsByIds(
                    input.projectId(), input.evidenceLogIds()
            );
            for (SanitizedEvidenceLog logRow : logs) {
                if (attached >= maxEvidence) {
                    break;
                }
                String summary = buildSanitizedLogSummary(logRow);
                if (evidenceRepository.saveIfAbsent(new IncidentEvidence(
                        UUID.randomUUID(),
                        incident.getId().value(),
                        IncidentEvidenceType.LOG_EVENT,
                        logRow.logId().toString(),
                        summary,
                        logRow.occurredAt(),
                        IncidentSupportHelper.SYSTEM_ACTOR_ID,
                        now
                ))) {
                    attached++;
                }
            }
        }
    }

    public static String buildSanitizedLogSummary(SanitizedEvidenceLog logRow) {
        String base = "[" + logRow.level() + "] "
                + (logRow.exceptionType() != null ? logRow.exceptionType() + ": " : "")
                + logRow.message();
        return IncidentTextSanitizer.sanitizeAndBound(base, 500);
    }
}
