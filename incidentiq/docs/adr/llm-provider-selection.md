# ADR — Configurable Multi-Provider Selection (OpenAI, Ollama, Test)

## Status
Accepted (Phase 08)

## Context
Deployments need cloud LLM quality (`OPENAI`) for production clusters, zero-cost local inference (`OLLAMA`) for offline/local evaluation, and deterministic fault-injectable execution (`TEST`) for automated CI verification without external network dependencies.

## Decision
Model `LlmProvider` (`OPENAI`, `OLLAMA`, `TEST`) as a first-class domain value with system defaults in `incidentiq.ai.default-provider` and per-project overrides in `project_ai_settings`. Bind `DeterministicTestLlmProviderAdapter` strictly to `@Profile("test")` so it is never active in `dev` or `prod`.
