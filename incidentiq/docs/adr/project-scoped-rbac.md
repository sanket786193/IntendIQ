# ADR: Project-Scoped RBAC Separate from Global Platform Roles

- **Status**: Accepted
- **Date**: 2026-12-03

## Context

Users can belong to multiple projects with different responsibilities (e.g., `OWNER` in Project A, `VIEWER` in Project B). Embedding project permissions inside 15-minute stateless JWTs causes stale authorization when roles change or memberships are revoked.

## Decision

Keep global roles (`USER`, `ADMIN`) in `roles`/`user_roles` strictly separate from project roles (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`) in `project_members`:

- Evaluate project permissions dynamically against PostgreSQL via `ProjectAuthorizationService` (`ProjectAccessPort`).
- Conceal non-existent or non-member project IDs with `404 Not Found` and reject insufficient member permissions with `403 Forbidden`.
- Global `ADMIN` does not silently bypass project membership.

## Consequences

- **Positive**: Immediate permission revocation, zero cross-project IDOR leakage, and clean separation of tenant authorization from JWT claims.
- **Trade-offs**: Adds one indexed primary-key membership lookup per project-scoped request.
