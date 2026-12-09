package com.incidentiq.incident;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.incident.domain.exception.IncidentAlreadyResolvedException;
import com.incidentiq.incident.domain.exception.InvalidIncidentAssignmentException;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.exception.InvalidIncidentMergeException;
import com.incidentiq.incident.domain.exception.InvalidIncidentReopenException;
import com.incidentiq.incident.domain.exception.InvalidIncidentTransitionException;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentId;
import com.incidentiq.incident.domain.model.IncidentPostmortem;
import com.incidentiq.incident.domain.model.IncidentResponseCycle;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentSource;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.PostmortemStatus;
import com.incidentiq.incident.domain.service.IncidentTextSanitizer;
import com.incidentiq.incident.domain.service.IncidentTitleGenerator;
import com.incidentiq.incident.domain.state.IncidentTransitionPolicy;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IncidentDomainAndStateMachineTest {

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final UUID USER_A = UUID.randomUUID();
    private static final UUID USER_B = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-04T10:00:00Z");

    @Test
    void supportsValidLifecycleTransitionsAndReopeningWhilePreservingOriginalSeverity() {
        Incident incident = Incident.createAutomatic(
                IncidentId.random(), PROJECT_ID, SERVICE_ID, "INC-000001",
                "Payment Service — Repeated database connection failures",
                "Timeout threshold exceeded", IncidentSeverity.HIGH, "PRODUCTION",
                UUID.randomUUID(), UUID.randomUUID(), "fp-1", UUID.randomUUID(),
                "ERROR_COUNT", 12, 5, 60, T0.minusSeconds(30), T0
        );

        assertThat(incident.getSource()).isEqualTo(IncidentSource.AUTOMATIC);
        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.OPEN);
        assertThat(incident.getOriginalSeverity()).isEqualTo(IncidentSeverity.HIGH);

        // First acknowledge assigns unassigned incident to acting responder
        assertThat(incident.acknowledge(USER_A, T0.plusSeconds(20))).isTrue();
        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.ACKNOWLEDGED);
        assertThat(incident.getAssignedTo()).isEqualTo(USER_A);
        assertThat(incident.getAcknowledgedAt()).isEqualTo(T0.plusSeconds(20));

        // Repeated acknowledgment returns false cleanly
        assertThat(incident.acknowledge(USER_B, T0.plusSeconds(25))).isFalse();
        assertThat(incident.getAssignedTo()).isEqualTo(USER_A);

        // Reassign and investigate
        UUID prevAssignee = incident.assign(USER_B, T0.plusSeconds(30));
        assertThat(prevAssignee).isEqualTo(USER_A);
        assertThat(incident.startInvestigation(USER_B, "Pool saturated", "Leak in retry filter", T0.plusSeconds(40), 10000))
                .isEqualTo(IncidentStatus.ACKNOWLEDGED);
        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.INVESTIGATING);

        // Severity escalation preserves originalSeverity
        IncidentSeverity prevSev = incident.changeSeverity(IncidentSeverity.CRITICAL, "Total checkout outage", T0.plusSeconds(45));
        assertThat(prevSev).isEqualTo(IncidentSeverity.HIGH);
        assertThat(incident.getSeverity()).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(incident.getOriginalSeverity()).isEqualTo(IncidentSeverity.HIGH);

        // Mitigate -> return to Investigating -> Mitigate -> Resolve -> Reopen
        assertThat(incident.mitigate("Pool restarted", T0.plusSeconds(60), 10000)).isEqualTo(IncidentStatus.INVESTIGATING);
        assertThat(incident.startInvestigation(USER_B, null, null, T0.plusSeconds(90), 10000)).isEqualTo(IncidentStatus.MITIGATED);
        assertThat(incident.mitigate("Rate limit enabled", T0.plusSeconds(120), 10000)).isEqualTo(IncidentStatus.INVESTIGATING);
        assertThat(incident.resolve("Connection leak fixed", T0.plusSeconds(180))).isEqualTo(IncidentStatus.MITIGATED);
        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(incident.getResolvedAt()).isEqualTo(T0.plusSeconds(180));

        // Reopen increments reopenCount and keeps prior resolution/acknowledgment timestamps intact
        assertThat(incident.reopen("Timeouts recurred after deploy", T0.plusSeconds(240))).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.OPEN);
        assertThat(incident.getReopenCount()).isEqualTo(1);
        assertThat(incident.getAcknowledgedAt()).isEqualTo(T0.plusSeconds(20));
        assertThat(incident.getResolvedAt()).isEqualTo(T0.plusSeconds(180));
    }

    @Test
    void rejectsInvalidStateTransitionsAssignmentSeverityAndMergeInvariants() {
        Incident manual = Incident.createManual(
                IncidentId.random(), PROJECT_ID, SERVICE_ID, "INC-000002",
                "Manual API timeout", "Desc", IncidentSeverity.MEDIUM, "STAGING",
                "idem-1", T0, USER_A, T0, 255, 10000
        );

        // OPEN cannot jump directly to MITIGATED or REOPEN
        assertThatThrownBy(() -> manual.mitigate("Quick fix", T0.plusSeconds(10), 10000))
                .isInstanceOf(InvalidIncidentTransitionException.class);
        assertThatThrownBy(() -> manual.reopen("Not resolved yet", T0.plusSeconds(10)))
                .isInstanceOf(InvalidIncidentReopenException.class);
        assertThatThrownBy(() -> manual.unassign(T0.plusSeconds(10)))
                .isInstanceOf(InvalidIncidentAssignmentException.class);
        assertThatThrownBy(() -> manual.changeSeverity(IncidentSeverity.HIGH, "  ", T0.plusSeconds(10)))
                .isInstanceOf(InvalidIncidentInputException.class);

        // Self-merge disallowed; MERGED is terminal
        assertThatThrownBy(() -> manual.markMerged(manual.getId().value(), T0.plusSeconds(10)))
                .isInstanceOf(InvalidIncidentMergeException.class);
        UUID targetId = UUID.randomUUID();
        manual.markMerged(targetId, T0.plusSeconds(10));
        assertThat(manual.getStatus()).isEqualTo(IncidentStatus.MERGED);
        assertThat(IncidentTransitionPolicy.isTransitionAllowed(IncidentStatus.MERGED, IncidentStatus.OPEN)).isFalse();
        assertThatThrownBy(() -> manual.acknowledge(USER_A, T0.plusSeconds(20)))
                .isInstanceOf(InvalidIncidentTransitionException.class);

        // Already resolved incident cannot be resolved again or modified without reopening
        Incident resolved = Incident.createManual(
                IncidentId.random(), PROJECT_ID, SERVICE_ID, "INC-000003",
                "Resolved incident", "Desc", IncidentSeverity.LOW, "DEVELOPMENT",
                null, T0, USER_A, T0, 255, 10000
        );
        resolved.resolve("Fixed", T0.plusSeconds(50));
        assertThatThrownBy(() -> resolved.resolve("Fixed again", T0.plusSeconds(60)))
                .isInstanceOf(IncidentAlreadyResolvedException.class);
        assertThatThrownBy(() -> resolved.reopen("  ", T0.plusSeconds(70)))
                .isInstanceOf(InvalidIncidentReopenException.class);
    }

    @Test
    void sanitizesXssAndSecretsGeneratesDeterministicTitlesAndProtectsPostmortemFinalization() {
        String dirty = "<script>alert(1)</script> password=mySecretValue Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig123";
        String clean = IncidentTextSanitizer.sanitizeAndBound(dirty, 500);
        assertThat(clean).doesNotContain("<script>").doesNotContain("mySecretValue").contains("&lt;script&gt;").contains("[REDACTED]");

        String title = IncidentTitleGenerator.generateTitle(
                "Payment Service", "ERROR_COUNT", "PostgreSQL connection timeout", 12, 5, 60
        );
        assertThat(title).isEqualTo("Payment Service — Repeated database or downstream connection failures");

        IncidentResponseCycle c1 = new IncidentResponseCycle(UUID.randomUUID(), UUID.randomUUID(), 1, T0, null, null, null);
        IncidentResponseCycle acked = c1.acknowledge(T0.plusSeconds(30)).mitigate(T0.plusSeconds(90)).resolve(T0.plusSeconds(150));
        assertThat(acked.acknowledgedAt()).isEqualTo(T0.plusSeconds(30));
        assertThat(acked.resolvedAt()).isEqualTo(T0.plusSeconds(150));

        IncidentPostmortem pm = new IncidentPostmortem(
                UUID.randomUUID(), UUID.randomUUID(), c1.id(), "Summary", "Impact", "Root",
                null, null, null, null, null, List.of("Action 1"), USER_A, null,
                PostmortemStatus.FINALIZED, USER_A, USER_A, T0, T0, 0L
        );
        assertThatThrownBy(() -> pm.update(
                c1.id(), "Updated", null, null, null, null, null, null, null,
                List.of(), USER_A, null, PostmortemStatus.DRAFT, USER_A, T0.plusSeconds(10)
        )).isInstanceOf(InvalidIncidentInputException.class);
    }
}
