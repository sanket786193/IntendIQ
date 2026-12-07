# Prompt Injection & Secret Redaction Controls

## Layered Defense Against Untrusted Operational Data

Incident logs, exception messages, stack traces, and human responder comments are untrusted external inputs. IncidentIQ protects LLM prompts and downstream outputs in four layers:

1. **Ingress & Context Sanitization (`ContextSanitizer.sanitizeAndBound`)**:
   - Strips ASCII control characters (`\u0000`–`\u001F`, `\u007F`).
   - Redacts PEM private keys, URI embedded credentials, `iiq_*` service keys, `sk-*` OpenAI keys, `Bearer` tokens, compact JWTs (`eyJ...`), and sensitive key-value pairs (`password=`, `api_key:`, `token=`, etc.).
   - Escapes `<` and `>` as `&lt;` / `&gt;` so adversarial log text cannot close untrusted prompt delimiter blocks (such as `<system>` or `</EVIDENCE_DATA>`).
   - Enforces strict per-field character limits and bounded regex quantifiers to avoid ReDoS.
2. **Instruction / Evidence Separation (`PromptTemplateService`)**:
   - System instructions live strictly in `root-cause-system-v1.txt`; untrusted operational evidence is rendered strictly inside delimited sections in `root-cause-user-v1.txt`.
3. **Scoped Read-Only Tool Execution (`IncidentInvestigationTools`)**:
   - Tool query arguments (`level`, `keyword`, `traceId`) are sanitized and bounded to 128 chars; `projectId` and `incidentId` cannot be supplied by the model.
4. **Output Verification (`AiResponseValidator`)**:
   - Rejects destructive commands, ungrounded evidence IDs, and responses flagged by `ContextSanitizer.containsUnsanitizedSecret(...)` before database commit.
