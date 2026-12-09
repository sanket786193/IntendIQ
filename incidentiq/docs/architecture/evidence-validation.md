# 9-Stage AI Response Validation & Evidence Grounding

Every LLM output (or pre-parsed `StructuredAiOutput`) must pass all 9 validation stages in `AiResponseValidator` before persistence:

1. **JSON Parsing & Size Guard**: Rejects blank payloads, payloads exceeding 64KB, and malformed JSON (`JacksonStructuredOutputCodecAdapter`).
2. **Required Top-Level Fields & Sanitization**: Sanitizes and bounds `summary` (<= 4000 chars).
3. **Strict Enum Validation**: Parses `analysisStatus` (`HYPOTHESES_AVAILABLE` | `INSUFFICIENT_EVIDENCE`), `confidence` (`HIGH` | `MEDIUM` | `LOW`), `priority`, `category`, and `riskLevel`.
4. **Collection Size Bounds**: Caps `observations`, `hypotheses`, `recommendations`, `missingEvidence`, and `limitations` to 20 items each.
5. **Observation Grounding**: Every cited evidence ID must exist in `context.registeredEvidenceIds()`.
6. **Hypothesis Evidence Consistency**:
   - All `supportingEvidenceIds` and `contradictingEvidenceIds` must belong to `context.registeredEvidenceIds()`.
   - When `analysisStatus = HYPOTHESES_AVAILABLE`, at least one hypothesis must exist, and every hypothesis must cite at least one valid supporting evidence ID.
   - `INSUFFICIENT_EVIDENCE` permits empty hypotheses so the model never fabricates a root cause.
7. **Sanitization of Text & Lists**: Applies `ContextSanitizer.sanitizeAndBound` to observation descriptions, hypothesis titles/descriptions, verification steps, missing evidence, and limitations.
8. **Advisory Recommendation & Destructive Command Guard**:
   - Rejects destructive shell/SQL actions matching `rm -rf`, `kubectl delete`, `drop table`, `truncate table`, `sudo `, or `curl ... | sh`.
   - Enforces `requiresHumanApproval = true` for `MITIGATION`, `PERMANENT_FIX`, or recommendations mentioning `restart`, `deploy`, `rollback`, `config`, or `scale`.
9. **Credential & Secret Leakage Prevention**: Re-serializes the DTO and rejects the response if `ContextSanitizer.containsUnsanitizedSecret` detects API keys (`sk-`, `iiq_`), PEM private keys, or JWTs.

## Bounded Self-Correction Pass

If the initial model call fails parsing or validation, `InvestigationExecutionService` performs **at most 1 bounded repair pass** using `prompts/analysis/response-correction-v1.txt` containing only the validation error list, valid `E1..En` identifiers, and a truncated snippet. If the repair attempt also fails, the job fails safely without committing hallucinated or unsafe output.
