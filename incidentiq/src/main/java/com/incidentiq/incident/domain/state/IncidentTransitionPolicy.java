package com.incidentiq.incident.domain.state;

import com.incidentiq.incident.domain.exception.InvalidIncidentTransitionException;
import com.incidentiq.incident.domain.model.IncidentStatus;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative incident lifecycle state transition policy.
 *
 * <ul>
 *   <li>{@code OPEN} -> {@code ACKNOWLEDGED, INVESTIGATING, RESOLVED, MERGED}</li>
 *   <li>{@code ACKNOWLEDGED} -> {@code INVESTIGATING, MITIGATED, RESOLVED, MERGED}</li>
 *   <li>{@code INVESTIGATING} -> {@code MITIGATED, RESOLVED, MERGED}</li>
 *   <li>{@code MITIGATED} -> {@code INVESTIGATING, RESOLVED, MERGED}</li>
 *   <li>{@code RESOLVED} -> {@code OPEN} (only through explicit reopen)</li>
 *   <li>{@code MERGED} -> terminal (no further transitions)</li>
 * </ul>
 */
public final class IncidentTransitionPolicy {

    private static final Map<IncidentStatus, Set<IncidentStatus>> ALLOWED_TRANSITIONS;

    static {
        EnumMap<IncidentStatus, Set<IncidentStatus>> map = new EnumMap<>(IncidentStatus.class);
        map.put(IncidentStatus.OPEN, EnumSet.of(
                IncidentStatus.ACKNOWLEDGED,
                IncidentStatus.INVESTIGATING,
                IncidentStatus.RESOLVED,
                IncidentStatus.MERGED
        ));
        map.put(IncidentStatus.ACKNOWLEDGED, EnumSet.of(
                IncidentStatus.INVESTIGATING,
                IncidentStatus.MITIGATED,
                IncidentStatus.RESOLVED,
                IncidentStatus.MERGED
        ));
        map.put(IncidentStatus.INVESTIGATING, EnumSet.of(
                IncidentStatus.MITIGATED,
                IncidentStatus.RESOLVED,
                IncidentStatus.MERGED
        ));
        map.put(IncidentStatus.MITIGATED, EnumSet.of(
                IncidentStatus.INVESTIGATING,
                IncidentStatus.RESOLVED,
                IncidentStatus.MERGED
        ));
        map.put(IncidentStatus.RESOLVED, EnumSet.of(IncidentStatus.OPEN));
        map.put(IncidentStatus.MERGED, EnumSet.noneOf(IncidentStatus.class));
        ALLOWED_TRANSITIONS = Map.copyOf(map);
    }

    private IncidentTransitionPolicy() {
    }

    public static boolean isTransitionAllowed(IncidentStatus from, IncidentStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static void validateTransition(IncidentStatus from, IncidentStatus to) {
        if (!isTransitionAllowed(from, to)) {
            throw new InvalidIncidentTransitionException(
                    "Invalid incident lifecycle transition from " + from + " to " + to
            );
        }
    }
}
