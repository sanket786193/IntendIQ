# Prompt Engineering & Version Management

All prompt templates are classpath-versioned under `src/main/resources/prompts/analysis/` and loaded by `ClasspathPromptTemplateAdapter` + `PromptTemplateService`:

| Template | Purpose | Version Identifier |
| --- | --- | --- |
| `root-cause-system-v1.txt` | System instructions enforcing advisory-only behavior, delimiter trust boundary, `E1..En` grounding, and `INSUFFICIENT_EVIDENCE` policy | `root-cause-v1` |
| `root-cause-user-v1.txt` | Delimited untrusted operational evidence sections (`incident`, `service`, `detection`, `evidenceRegistry`, `logGroups`, `historySection`) + JSON schema | `root-cause-v1` |
| `incident-summary-v1.txt` | Concise responder-oriented summary template for `InvestigationType.SUMMARY_ONLY` | `incident-summary-v1` |
| `remediation-v1.txt` | Remediation guidance instructions reinforcing human approval and verification checks | Referenced advisory rules |
| `response-correction-v1.txt` | Single bounded validation-repair prompt listing exact validation failures and valid `E1..En` IDs | Repair pass |

Every `incident_analyses` and `investigation_jobs` row records `prompt_version` for full reproducibility and regression auditing.
