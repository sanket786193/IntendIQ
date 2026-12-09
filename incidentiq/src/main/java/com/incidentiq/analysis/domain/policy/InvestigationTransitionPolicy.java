package com.incidentiq.analysis.domain.policy;

import com.incidentiq.analysis.domain.exception.InvalidInvestigationTransitionException;
import com.incidentiq.analysis.domain.model.InvestigationStatus;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative investigation job lifecycle state transition policy.
 */
public final class InvestigationTransitionPolicy {

    private static final Map<InvestigationStatus, Set<InvestigationStatus>> ALLOWED;

    static {
        EnumMap<InvestigationStatus, Set<InvestigationStatus>> map = new EnumMap<>(InvestigationStatus.class);
        map.put(InvestigationStatus.QUEUED, EnumSet.of(
                InvestigationStatus.RUNNING,
                InvestigationStatus.CANCELLED
        ));
        map.put(InvestigationStatus.RUNNING, EnumSet.of(
                InvestigationStatus.COMPLETED,
                InvestigationStatus.RETRY_SCHEDULED,
                InvestigationStatus.FAILED,
                InvestigationStatus.CANCELLED
        ));
        map.put(InvestigationStatus.RETRY_SCHEDULED, EnumSet.of(
                InvestigationStatus.RUNNING,
                InvestigationStatus.CANCELLED
        ));
        map.put(InvestigationStatus.COMPLETED, EnumSet.noneOf(InvestigationStatus.class));
        map.put(InvestigationStatus.FAILED, EnumSet.noneOf(InvestigationStatus.class));
        map.put(InvestigationStatus.CANCELLED, EnumSet.noneOf(InvestigationStatus.class));
        ALLOWED = Map.copyOf(map);
    }

    private InvestigationTransitionPolicy() {
    }

    public static boolean isTransitionAllowed(InvestigationStatus from, InvestigationStatus to) {
        return from != null && to != null && ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static void validateTransition(InvestigationStatus from, InvestigationStatus to) {
        if (!isTransitionAllowed(from, to)) {
            throw new InvalidInvestigationTransitionException(
                    "Invalid investigation job transition from " + from + " to " + to
            );
        }
    }
}
