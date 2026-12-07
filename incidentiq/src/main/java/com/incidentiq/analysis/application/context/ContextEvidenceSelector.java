package com.incidentiq.analysis.application.context;

import com.incidentiq.analysis.application.port.out.IncidentContextPort.AttachedEvidence;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.DetectionSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.IncidentSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.LogSample;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.InvestigationContext.CompressedLogGroup;
import com.incidentiq.analysis.domain.service.ContextSanitizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic evidence selection, prioritization, deduplication, and repeated-message
 * compression for bounded LLM context assembly.
 */
@Component
public class ContextEvidenceSelector {

    private static final Pattern NUMBER_TOKEN = Pattern.compile("\\b\\d{2,}\\b");
    private static final Pattern UUID_TOKEN = Pattern.compile(
            "\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b"
    );

    public SelectionResult selectAndCompress(
            UUID jobId,
            IncidentSnapshot incident,
            List<LogSample> candidateAndTraceLogs,
            int maxLogCount,
            int maxEvidenceItems,
            Instant now
    ) {
        List<EvidenceReference> registry = new ArrayList<>();
        Set<String> seenSourceKeys = new LinkedHashSet<>();
        int counter = 1;
        int omittedCount = 0;

        // Priority 1: Detection candidate snapshot
        DetectionSnapshot det = incident.detection();
        if (det != null && registry.size() < maxEvidenceItems) {
            String detSummary = ContextSanitizer.sanitizeAndBound(
                    "Rule=" + det.ruleType()
                            + " observed=" + det.observedValue()
                            + " threshold=" + det.configuredThreshold()
                            + " window=" + det.windowSeconds() + "s"
                            + (det.detectionReason() != null ? " — " + det.detectionReason() : ""),
                    500
            );
            registry.add(new EvidenceReference(
                    UUID.randomUUID(),
                    jobId,
                    "E" + (counter++),
                    "DETECTION_RESULT",
                    det.candidateId().toString(),
                    detSummary,
                    incident.createdAt(),
                    now
            ));
            seenSourceKeys.add("DETECTION_RESULT:" + det.candidateId());
        }

        // Priority 2: Explicitly attached incident evidence (preserves snapshot even after log retention)
        List<UUID> attachedLogIds = new ArrayList<>();
        if (incident.attachedEvidence() != null) {
            for (AttachedEvidence ev : incident.attachedEvidence()) {
                String key = ev.evidenceType() + ":" + ev.sourceResourceId();
                if (!seenSourceKeys.add(key)) {
                    continue;
                }
                if ("LOG_EVENT".equals(ev.evidenceType())) {
                    try {
                        attachedLogIds.add(UUID.fromString(ev.sourceResourceId()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (registry.size() >= maxEvidenceItems) {
                    omittedCount++;
                    continue;
                }
                registry.add(new EvidenceReference(
                        UUID.randomUUID(),
                        jobId,
                        "E" + (counter++),
                        ev.evidenceType(),
                        ev.sourceResourceId(),
                        ContextSanitizer.sanitizeAndBound(ev.sanitizedSummary(), 500),
                        ev.sourceTimestamp(),
                        now
                ));
            }
        }

        // Priority 3-6: Relevant logs ordered deterministically by severity priority then timestamp
        List<LogSample> prioritizedLogs = candidateAndTraceLogs == null
                ? List.of()
                : candidateAndTraceLogs.stream()
                .sorted(Comparator
                        .comparingInt((LogSample l) -> logPriority(l, attachedLogIds))
                        .thenComparing(LogSample::occurredAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(LogSample::logId))
                .toList();

        List<LogSample> boundedLogs = new ArrayList<>();
        for (LogSample sample : prioritizedLogs) {
            if (boundedLogs.size() >= maxLogCount) {
                omittedCount++;
                continue;
            }
            boundedLogs.add(sample);
        }

        // Group repeated messages deterministically while preserving representative evidence IDs
        Map<String, List<LogSample>> grouped = new LinkedHashMap<>();
        for (LogSample sample : boundedLogs) {
            String groupKey = (sample.level() == null ? "INFO" : sample.level())
                    + "|" + (sample.exceptionType() == null ? "" : sample.exceptionType())
                    + "|" + normalizeTemplate(sample.message());
            grouped.computeIfAbsent(groupKey, k -> new ArrayList<>()).add(sample);
        }

        // Map already-registered LOG_EVENT sourceIds to their E-identifier
        Map<String, String> logIdToEvidenceId = new LinkedHashMap<>();
        for (EvidenceReference ref : registry) {
            if ("LOG_EVENT".equals(ref.evidenceType())) {
                logIdToEvidenceId.put(ref.sourceResourceId(), ref.evidenceIdentifier());
            }
        }

        List<CompressedLogGroup> logGroups = new ArrayList<>();
        for (List<LogSample> samples : grouped.values()) {
            LogSample first = samples.getFirst();
            LogSample last = samples.getLast();
            List<String> repIds = new ArrayList<>();
            int repsNeeded = Math.min(3, samples.size());
            for (int i = 0; i < repsNeeded; i++) {
                LogSample rep = samples.get(i);
                String srcId = rep.logId().toString();
                String existingEvId = logIdToEvidenceId.get(srcId);
                if (existingEvId != null) {
                    repIds.add(existingEvId);
                } else if (registry.size() < maxEvidenceItems) {
                    String evId = "E" + (counter++);
                    String summary = ContextSanitizer.sanitizeAndBound(
                            "[" + rep.level() + "] "
                                    + (rep.exceptionType() != null ? rep.exceptionType() + ": " : "")
                                    + rep.message(),
                            500
                    );
                    registry.add(new EvidenceReference(
                            UUID.randomUUID(),
                            jobId,
                            evId,
                            "LOG_EVENT",
                            srcId,
                            summary,
                            rep.occurredAt(),
                            now
                    ));
                    logIdToEvidenceId.put(srcId, evId);
                    repIds.add(evId);
                } else {
                    omittedCount++;
                }
            }

            logGroups.add(new CompressedLogGroup(
                    first.level(),
                    ContextSanitizer.sanitizeAndBound(first.exceptionType(), 150),
                    ContextSanitizer.sanitizeAndBound(normalizeTemplate(first.message()), 400),
                    samples.size(),
                    first.occurredAt(),
                    last.occurredAt(),
                    List.copyOf(repIds),
                    ContextSanitizer.sanitizeAndBound(first.topStackFrame(), 256),
                    ContextSanitizer.sanitizeAndBound(first.traceId(), 64)
            ));
        }

        return new SelectionResult(
                List.copyOf(registry),
                List.copyOf(logGroups),
                omittedCount,
                omittedCount > 0
        );
    }

    private int logPriority(LogSample sample, List<UUID> attachedLogIds) {
        if (attachedLogIds.contains(sample.logId())) {
            return 0;
        }
        if ("FATAL".equalsIgnoreCase(sample.level())) {
            return 1;
        }
        if ("ERROR".equalsIgnoreCase(sample.level())) {
            return 2;
        }
        if (sample.httpStatus() != null && sample.httpStatus() >= 500) {
            return 3;
        }
        if (sample.durationMs() != null && sample.durationMs() >= 1000L) {
            return 4;
        }
        if ("WARN".equalsIgnoreCase(sample.level())) {
            return 5;
        }
        return 6;
    }

    public static String normalizeTemplate(String rawMessage) {
        if (rawMessage == null) {
            return "";
        }
        String s = UUID_TOKEN.matcher(rawMessage).replaceAll("<uuid>");
        s = NUMBER_TOKEN.matcher(s).replaceAll("<num>");
        return s.trim();
    }

    public record SelectionResult(
            List<EvidenceReference> evidenceRegistry,
            List<CompressedLogGroup> logGroups,
            int omittedEventCount,
            boolean truncated
    ) {
    }
}
