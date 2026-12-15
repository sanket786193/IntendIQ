package com.incidentiq.demo.application.port.in;

import com.incidentiq.demo.domain.model.DemoModels.DemoKnowledgeDoc;
import com.incidentiq.demo.domain.model.DemoModels.DemoSessionSnapshot;
import com.incidentiq.demo.domain.model.DemoScenarioType;
import java.util.List;
import java.util.UUID;

public interface DemoSessionUseCase {

    CreatedDemoSession createSession(String clientKey);

    DemoSessionSnapshot getSnapshot(UUID sessionId, String demoToken);

    DemoSessionSnapshot simulateScenario(UUID sessionId, String demoToken, DemoScenarioType scenario, String clientKey);

    DemoSessionSnapshot triggerDeterministicAnalysis(UUID sessionId, String demoToken, UUID incidentId);

    DemoSessionSnapshot transitionIncident(UUID sessionId, String demoToken, UUID incidentId, String action, String summary);

    List<DemoKnowledgeDoc> searchKnowledge(UUID sessionId, String demoToken, String query);

    void deleteSession(UUID sessionId, String demoToken);

    int purgeExpiredSessions();

    record CreatedDemoSession(
            String demoToken,
            DemoSessionSnapshot snapshot
    ) {
    }
}
