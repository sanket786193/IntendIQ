# IncidentIQ API Conventions (Planned)

> [!NOTE]
> No business REST endpoints are implemented in Phase 1. These conventions govern all APIs built in Phase 2+.

---

## 1. URL & Versioning Conventions

- Base prefix: `/api/v1`
- Resource-oriented plural nouns, lowercase kebab-case:
  - `/api/v1/auth/**` (`auth`)
  - `/api/v1/users/**` (`user`)
  - `/api/v1/projects/**` (`project`)
  - `/api/v1/services/**` (`service`)
  - `/api/v1/ingestion/**` (`ingestion`)
  - `/api/v1/detection/rules/**` (`detection`)
  - `/api/v1/incidents/**` (`incident`)
  - `/api/v1/incidents/{incidentId}/analysis/**` (`analysis`)
  - `/api/v1/knowledge/**` (`rag`)
  - `/api/v1/notifications/**` (`notification`)
  - `/api/v1/audit-logs/**` (`audit`)

---

## 2. Request & Response Separation

- Controllers live in `<module>.infrastructure.web.controller`.
- Inbound payloads use immutable Java `record` DTOs in `web.dto.request` annotated with Jakarta Bean Validation (`@NotBlank`, `@NotNull`, `@Size`, etc.).
- Outbound payloads use dedicated `record` DTOs in `web.dto.response`.
- **Never** accept or return JPA entities (`persistence.entity`) or internal domain aggregates directly in controllers.

---

## 3. Standard Response & Error Format

- **Success Envelopes**: Standardized response structures in `com.incidentiq.common.response` for single-resource and paginated responses (`page`, `size`, `totalElements`, `totalPages`).
- **Errors**: Standardized **RFC 7807 `ProblemDetail`** (or unified error payload) handled centrally via `@RestControllerAdvice` in `common` / `config`:
  - `type`, `title`, `status`, `detail`, `instance`
  - Extension fields: `errorCode`, `timestamp`, `traceId`, and `fieldErrors` (for validation failures).

---

## 4. Security & Idempotency Conventions

- All non-public endpoints require Bearer JWT authentication (`Authorization: Bearer <token>`), except `/api/v1/auth/login`, `/api/v1/auth/register`, `/actuator/health`, and service-key-authenticated `/api/v1/ingestion/**` endpoints.
- High-volume ingestion and webhook endpoints should support idempotency keys / payload fingerprinting.
