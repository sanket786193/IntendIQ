# ADR: Soft Archival Strategy for Projects and Services

- **Status**: Accepted
- **Date**: 2026-12-03

## Context

Projects and monitored services accumulate historical audit trails, credentials, and (in later phases) incidents and root cause analyses. Hard deletion would break foreign-key references and erase compliance history.

## Decision

Support explicit lifecycle archival (`ACTIVE -> ARCHIVED` for projects, `ACTIVE/DISABLED -> ARCHIVED` for services) rather than permanent deletion:

- Archived projects allow read queries and `OWNER`-only restoration (`ARCHIVED -> ACTIVE`), while blocking updates, membership mutations, service registration, and credential verification.
- Archived services preserve historical audit/credential references while rejecting updates, re-enablement, and credential verification.

## Consequences

- **Positive**: Preserves auditability and prevents accidental catastrophic data loss.
- **Trade-offs**: Archived slugs remain reserved in the unique index until/unless an explicit deletion/purging policy is introduced later.
