package com.incidentiq.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.demo.application.port.in.DemoSessionUseCase.CreatedDemoSession;
import com.incidentiq.demo.application.usecase.DemoWorkspaceService;
import com.incidentiq.demo.domain.model.DemoModels.DemoIncident;
import com.incidentiq.demo.domain.model.DemoModels.DemoKnowledgeDoc;
import com.incidentiq.demo.domain.model.DemoModels.DemoSessionSnapshot;
import com.incidentiq.demo.domain.model.DemoScenarioType;
import com.incidentiq.demo.domain.model.DemoWorkspaceException;
import com.incidentiq.demo.domain.model.DemoWorkspaceException.Reason;
import com.incidentiq.demo.infrastructure.config.DemoProperties;
import com.incidentiq.demo.infrastructure.persistence.InMemoryDemoSessionRepository;
import com.incidentiq.demo.infrastructure.ratelimit.InMemoryDemoRateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DemoWorkspaceServiceTest {

    private MutableClock clock;
    private DemoProperties properties;
    private InMemoryDemoSessionRepository repository;
    private DemoWorkspaceService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-15T10:00:00Z"));
        properties = new DemoProperties();
        properties.setEnabled(true);
        properties.setSessionTtl(Duration.ofMinutes(30));
        properties.setMaxActiveSessions(10);
        properties.setMaxSimulationsPerSession(3);
        properties.setMaxAiAnalysesPerSession(2);
        properties.setSimulationsPerMinute(4);
        properties.setSessionsPerHourPerIp(5);

        repository = new InMemoryDemoSessionRepository();
        service = new DemoWorkspaceService(repository, new InMemoryDemoRateLimiter(clock), properties, clock);
    }

    @Test
    void seedsCommercePlatformAndEnforcesTenantTokenIsolation() {
        CreatedDemoSession sessionA = service.createSession("10.0.0.1");
        CreatedDemoSession sessionB = service.createSession("10.0.0.2");

        DemoSessionSnapshot snapA = sessionA.snapshot();
        assertThat(snapA.projectName()).isEqualTo("Commerce Platform");
        assertThat(snapA.mode()).isEqualTo(DemoWorkspaceService.DEMO_MODE_LABEL);
        assertThat(snapA.services()).hasSize(5);
        assertThat(snapA.rules()).hasSize(4);
        assertThat(snapA.knowledgeDocs()).hasSize(3);

        // Session B token MUST NOT access Session A
        assertThatThrownBy(() -> service.getSnapshot(snapA.sessionId(), sessionB.demoToken()))
                .isInstanceOf(DemoWorkspaceException.class)
                .extracting("reason").isEqualTo(Reason.FORBIDDEN);

        assertThatThrownBy(() -> service.simulateScenario(
                snapA.sessionId(), sessionB.demoToken(), DemoScenarioType.DB_EXHAUSTION, "10.0.0.2"))
                .isInstanceOf(DemoWorkspaceException.class)
                .extracting("reason").isEqualTo(Reason.FORBIDDEN);
    }

    @Test
    void executesScenarioSuppressesExternalAlertsAndEnforcesAiAndSimulationQuotas() {
        CreatedDemoSession session = service.createSession("10.0.0.3");
        UUID sid = session.snapshot().sessionId();

        DemoSessionSnapshot afterSim = service.simulateScenario(
                sid, session.demoToken(), DemoScenarioType.DB_EXHAUSTION, "10.0.0.3");
        DemoIncident newest = afterSim.incidents().getFirst();
        assertThat(newest.status()).isEqualTo("OPEN");
        assertThat(newest.serviceName()).isEqualTo("Payment Service");
        assertThat(afterSim.notifications().getFirst().externalDeliverySuppressed()).isTrue();
        assertThat(afterSim.lastSimulationTrace()).hasSize(7);

        // Trigger deterministic AI twice (hits maxAiAnalysesPerSession=2)
        DemoSessionSnapshot afterAi1 = service.triggerDeterministicAnalysis(sid, session.demoToken(), newest.id());
        assertThat(afterAi1.incidents().getFirst().analysis()).isNotNull();
        assertThat(afterAi1.incidents().getFirst().analysis().mode()).isEqualTo(DemoWorkspaceService.DEMO_MODE_LABEL);

        service.triggerDeterministicAnalysis(sid, session.demoToken(), newest.id());
        assertThatThrownBy(() -> service.triggerDeterministicAnalysis(sid, session.demoToken(), newest.id()))
                .isInstanceOf(DemoWorkspaceException.class)
                .extracting("reason").isEqualTo(Reason.QUOTA_EXCEEDED);

        // Transition incident cleanly to RESOLVED
        DemoSessionSnapshot resolved = service.transitionIncident(sid, session.demoToken(), newest.id(), "RESOLVE", "Pool recovered");
        assertThat(resolved.incidents().getFirst().status()).isEqualTo("RESOLVED");

        // Search knowledge inside session
        List<DemoKnowledgeDoc> docs = service.searchKnowledge(sid, session.demoToken(), "HikariPool");
        assertThat(docs).isNotEmpty();

        // Simulation quota capped at 3
        service.simulateScenario(sid, session.demoToken(), DemoScenarioType.PAYMENT_HTTP_500, "10.0.0.3");
        service.simulateScenario(sid, session.demoToken(), DemoScenarioType.REDIS_UNAVAILABILITY, "10.0.0.3");
        assertThatThrownBy(() -> service.simulateScenario(
                sid, session.demoToken(), DemoScenarioType.CRITICAL_FATAL_FAILURE, "10.0.0.3"))
                .isInstanceOf(DemoWorkspaceException.class)
                .extracting("reason").isEqualTo(Reason.QUOTA_EXCEEDED);
    }

    @Test
    void enforcesPerMinuteSimulationRateLimitAndPurgesOnlyExpiredSessions() {
        CreatedDemoSession expiringSession = service.createSession("10.0.0.4");
        properties.setSimulationsPerMinute(2);
        properties.setMaxSimulationsPerSession(10);

        UUID sid = expiringSession.snapshot().sessionId();
        service.simulateScenario(sid, expiringSession.demoToken(), DemoScenarioType.DB_EXHAUSTION, "10.0.0.4");
        service.simulateScenario(sid, expiringSession.demoToken(), DemoScenarioType.PAYMENT_HTTP_500, "10.0.0.4");

        assertThatThrownBy(() -> service.simulateScenario(
                sid, expiringSession.demoToken(), DemoScenarioType.REDIS_UNAVAILABILITY, "10.0.0.4"))
                .isInstanceOf(DemoWorkspaceException.class)
                .extracting("reason").isEqualTo(Reason.RATE_LIMITED);

        // Advance 20 minutes: create fresh session B while session A still has 10m left
        clock.advance(Duration.ofMinutes(20));
        CreatedDemoSession freshSession = service.createSession("10.0.0.5");

        // Advance 15 more minutes: session A expired (35m > 30m), fresh session B remains active (15m < 30m)
        clock.advance(Duration.ofMinutes(15));
        int purged = service.purgeExpiredSessions();
        assertThat(purged).isEqualTo(1);
        assertThat(service.getSnapshot(freshSession.snapshot().sessionId(), freshSession.demoToken()).projectName())
                .isEqualTo("Commerce Platform");
        assertThatThrownBy(() -> service.getSnapshot(sid, expiringSession.demoToken()))
                .isInstanceOf(DemoWorkspaceException.class)
                .extracting("reason").isEqualTo(Reason.NOT_FOUND);
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) { this.current = initial; }
        void advance(Duration d) { this.current = this.current.plus(d); }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return current; }
    }
}
