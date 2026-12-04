# ADR: Deterministic Rule-Based Incident Detection (No LLM in Live Loop)

## Status
Accepted (Phase 06)

## Decision
Implement deterministic, explainable detection strategies (`ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, `CRITICAL_EVENT`) assembled via `DetectionStrategyRegistry`. Defer AI/LLM root-cause analysis strictly to future phases so live detection stays fast, reproducible, and free of non-deterministic hallucinations.
