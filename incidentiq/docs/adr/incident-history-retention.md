# ADR: Bounded Sanitized Evidence Snapshots vs Log Retention

## Context
Raw log events are retained for 30 days by `LogRetentionService`, whereas compliance/postmortem incident investigations require long-lived evidence.

## Decision
Copy bounded, sanitized evidence summaries (`incident_evidence.sanitized_summary` <= 500 chars) and source timestamps during incident creation and evidence attachment.

## Consequences
Source log cleanup never invalidates historical incident context, while storage remains strictly bounded and free of raw secrets or multi-megabyte stack traces.
