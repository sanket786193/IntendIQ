# ADR — Evidence-Grounded RCA & Explicit Insufficient-Evidence Status

## Status
Accepted (Phase 08)

## Context
When incident logs lack stack traces or downstream error codes (e.g., generic HTTP 500s), general-purpose LLMs often invent plausible-sounding but false root causes.

## Decision
Assign deterministic identifiers (`E1..En`) to every sanitized evidence item exposed in prompts, persist those exact snapshots in `analysis_evidence`, enforce `AnalysisStatus.HYPOTHESES_AVAILABLE` vs `INSUFFICIENT_EVIDENCE` validation rules, and reject responses whose hypotheses fail to cite valid `E*` evidence IDs.
