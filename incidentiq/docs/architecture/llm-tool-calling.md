# Scoped Read-Only LLM Tool Calling

When `incidentiq.ai.tools.enabled=true`, `IncidentInvestigationTools.createScopedTools(projectId, incidentId, maxCalls)` registers 6 read-only Spring AI `FunctionToolCallback`s for the active `OpenAiProviderAdapter` or `OllamaProviderAdapter` call.

## Security & Tenancy Boundaries

1. **Server-Bound Scoping**: `projectId` and `incidentId` are captured in server-side closures from the authenticated/verified `InvestigationJob`. Tool input schemas never expose or accept `projectId` or `incidentId`.
2. **Read-Only Access**: Backed strictly by `IncidentToolQueryUseCase` (`AnalysisQueryAndFeedbackService`), returning bounded sanitized strings (`ContextSanitizer.sanitizeAndBound`). Tools cannot modify incident status, assignees, detection rules, credentials, or external infrastructure.
3. **Call-Count Cap**: Every tool callback passes through a per-investigation `AtomicInteger` guard capped at `Math.min(maxCalls, 20)` (`incidentiq.ai.tools.max-calls`, default `6`). Exceeding the limit throws an exception halting tool loops.

## Exposed Tools

| Tool Name | Input Arguments | Returned Sanitized Data |
| --- | --- | --- |
| `getIncidentDetails` | None (`Supplier<String>`) | Reference, title, severity, status, environment, human summary/suspected cause |
| `getIncidentEvidence` | `LimitRequest(limit)` | Up to `min(limit, 20)` attached evidence snapshots |
| `searchIncidentLogs` | `LogSearchRequest(level, keyword, traceId, limit)` | Bounded sanitized log excerpts within the incident window |
| `getDetectionRuleDetails` | None (`Supplier<String>`) | Rule name, type, window, severity, revision |
| `getServiceMetadata` | None (`Supplier<String>`) | Service name, environment, technology stack, version |
| `getIncidentTimeline` | `LimitRequest(limit)` | Chronological bounded incident timeline entries |
