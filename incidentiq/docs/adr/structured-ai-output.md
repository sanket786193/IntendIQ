# ADR — Strict Structured Output & Bounded Repair Pass

## Status
Accepted (Phase 08)

## Context
Free-form LLM markdown cannot be reliably queried, validated for hallucinated citations, or checked for unsafe shell commands.

## Decision
Use Spring AI `BeanOutputConverter<StructuredAiOutput>` paired with Jackson 3 schema generation, followed by a deterministic 9-stage `AiResponseValidator` and at most **one** bounded correction pass (`response-correction-v1.txt`). Persisted results store normalized structured JSONB alongside verified evidence snapshots (`analysis_evidence`).
