package com.incidentiq.detection.domain.algorithm;

import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.DetectionWindow.EvidenceSnapshot;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Exact half-open sliding window calculator enforcing {@code (windowEnd - duration, windowEnd]} semantics.
 * Used for both exact boundary checks and bounded historical rule simulation.
 */
public class SlidingWindowAggregator {

    public static Instant windowStart(Instant windowEnd, int windowSeconds) {
        return windowEnd.minusSeconds(windowSeconds);
    }

    public static boolean isInWindow(Instant occurredAt, Instant windowStart, Instant windowEnd) {
        return occurredAt.isAfter(windowStart) && !occurredAt.isAfter(windowEnd);
    }

    /**
     * In-memory bounded exact sliding-window buffer for simulation and unit testing.
     * Evicts observations outside {@code (maxSeenTime - windowSeconds, maxSeenTime]}
     * and prevents duplicate counting by {@code dedupKey}.
     */
    public static final class BoundedWindowBuffer {
        private final int windowSeconds;
        private final int maxEvidenceSnapshots;
        private final NavigableMap<Instant, List<WindowObservation>> byTime = new TreeMap<>();
        private final Map<String, Instant> seenDedupKeys = new HashMap<>();

        public BoundedWindowBuffer(int windowSeconds, int maxEvidenceSnapshots) {
            this.windowSeconds = windowSeconds;
            this.maxEvidenceSnapshots = Math.max(1, maxEvidenceSnapshots);
        }

        public void record(WindowObservation obs) {
            if (seenDedupKeys.containsKey(obs.dedupKey())) {
                return;
            }
            seenDedupKeys.put(obs.dedupKey(), obs.occurredAt());
            byTime.computeIfAbsent(obs.occurredAt(), k -> new ArrayList<>(2)).add(obs);
        }

        public DetectionWindow snapshotAt(Instant windowEnd) {
            Instant start = windowStart(windowEnd, windowSeconds);
            Iterator<Map.Entry<Instant, List<WindowObservation>>> it = byTime.headMap(start, true).entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Instant, List<WindowObservation>> expired = it.next();
                for (WindowObservation o : expired.getValue()) {
                    seenDedupKeys.remove(o.dedupKey());
                }
                it.remove();
            }

            int totalSamples = 0;
            int matchingCount = 0;
            int latencyViolations = 0;
            Long maxDuration = null;
            List<EvidenceSnapshot> evidence = new ArrayList<>();

            for (List<WindowObservation> entries : byTime.subMap(start, false, windowEnd, true).values()) {
                for (WindowObservation o : entries) {
                    if (o.isSample()) {
                        totalSamples++;
                    }
                    if (o.isError()) {
                        matchingCount++;
                    }
                    if (o.isLatencyViolation()) {
                        latencyViolations++;
                    }
                    if (o.durationMs() != null) {
                        maxDuration = maxDuration == null ? o.durationMs() : Math.max(maxDuration, o.durationMs());
                    }
                    if ((o.isError() || o.isLatencyViolation()) && evidence.size() < maxEvidenceSnapshots) {
                        evidence.add(o.evidenceSnapshot());
                    }
                }
            }

            return new DetectionWindow(
                    start,
                    windowEnd,
                    totalSamples,
                    matchingCount,
                    latencyViolations,
                    maxDuration,
                    evidence
            );
        }

        public record WindowObservation(
                String dedupKey,
                Instant occurredAt,
                boolean isSample,
                boolean isError,
                boolean isLatencyViolation,
                Long durationMs,
                EvidenceSnapshot evidenceSnapshot
        ) {
            public static WindowObservation of(
                    String dedupKey,
                    UUID logId,
                    String sourceEventId,
                    String evidenceType,
                    String summary,
                    Instant occurredAt,
                    boolean isSample,
                    boolean isError,
                    boolean isLatencyViolation,
                    Long durationMs
            ) {
                return new WindowObservation(
                        dedupKey,
                        occurredAt,
                        isSample,
                        isError,
                        isLatencyViolation,
                        durationMs,
                        new EvidenceSnapshot(logId, sourceEventId, evidenceType, summary, occurredAt)
                );
            }
        }
    }
}
