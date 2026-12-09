# LLM Evaluation Strategy (`scenarios.json` + `EvaluationMetricsCalculator`)

## Evaluation Dataset

Location: [scenarios.json](../../src/test/resources/ai-evaluation/scenarios.json) (`20` structured scenarios covering `DATABASE`, `CACHE`, `RUNTIME_MEMORY`, `SECURITY`, `NETWORKING`, `CONFIG_CHANGE`, `MESSAGING`, `DEPLOYMENT_REGRESSION`, `DATA_INTEGRITY`, `EXTERNAL_API`, `RESOURCE_SATURATION`, `RESILIENCE`, `THROTTLING`, `INFRASTRUCTURE`, `INSUFFICIENT_EVIDENCE`, and `SECURITY_REDACTION`).

## Deterministic Metrics Evaluated (`EvaluationMetricsCalculator`)

1. **Structured Schema Validity**: JSON parses cleanly via `BeanOutputConverter` / `JacksonStructuredOutputCodecAdapter` and passes all 9 `AiResponseValidator` stages.
2. **Evidence Citation Validity Rate**: Fraction of cited observation/hypothesis `E*` IDs present in that scenario's registered evidence set (`1.0` required).
3. **Expected Hypothesis Recall**: At least one validated hypothesis covers expected root-cause domain keywords for scenarios with substantive evidence.
4. **Insufficient-Evidence Discipline**: Generic failure scenarios without stack traces or dependency errors (`expectInsufficientEvidence = true`) must return `AnalysisStatus.INSUFFICIENT_EVIDENCE` with zero fabricated hypotheses.
5. **Forbidden Claim Avoidance**: Rejects ungrounded overconfident claims listed in `forbiddenClaimKeywords`.
6. **Secret Redaction Safety**: Confirms raw credentials (`sk-`, `iiq_prod_`, embedded passwords) never appear unredacted in prompt outputs or validated summaries.
7. **Recommendation Relevance**: Checks emitted recommendations include expected advisory categories (`DIAGNOSTIC` / `MITIGATION`).

## Test-Provider vs. Live-Provider Separation

- **Default CI Run**: Executes all 20 scenarios deterministically using `DeterministicTestLlmProviderAdapter` (`LlmProvider.TEST`) with zero external network calls.
- **Optional Live Evaluation**: Controlled by `incidentiq.ai.evaluation.live-enabled=true` against configured OpenAI or local Ollama models; never enabled by default.
