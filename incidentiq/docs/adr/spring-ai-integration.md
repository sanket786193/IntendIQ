# ADR — Spring AI 2.1.0 Integration Behind Outbound Port

## Status
Accepted (Phase 08)

## Context
IncidentIQ uses Spring Boot 4.2.0 and needs typed structured output (`BeanOutputConverter`), read-only tool callbacks (`FunctionToolCallback`), and multi-provider chat clients (`OpenAiChatModel`, `OllamaChatModel`) without leaking Spring AI SDK types into domain or application layers.

## Decision
Integrate `org.springframework.ai:spring-ai-starter-model-openai` and `spring-ai-starter-model-ollama` (`2.1.0`) exclusively inside `com.incidentiq.analysis.infrastructure.ai.*` adapters implementing `LlmProviderPort`, `StructuredOutputCodecPort`, and `IncidentInvestigationTools`. Keep `com.incidentiq.analysis.domain` and `com.incidentiq.analysis.application.port` free of `org.springframework.ai` imports (verified via `ArchitectureFitnessTest`).
