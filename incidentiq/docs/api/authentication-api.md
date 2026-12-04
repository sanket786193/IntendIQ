# Authentication & User API Specification (Phase 02)

All responses use `application/json` (or `application/problem+json` for errors) and include `X-Correlation-Id`.

---

## 1. Register User — `POST /api/v1/auth/register` (Public)

- **Behavior**: Normalizes email, validates NIST-aligned password policy (12–128 chars), assigns `USER` role only (any `roles` field in payload is ignored), hashes password with Argon2id, returns `201 Created`.
- **Conflict Policy**: Returns `409 Conflict` when the normalized email is already registered (see threat note in `security-architecture.md` regarding explicit conflict vs generic response).

**Request**
```json
{
  "firstName": "John",
  "lastName": "Doe",
  "email": "john@example.com",
  "password": "correct horse battery staple"
}
```

**Response (`201 Created`)**
```json
{
  "id": "b62f8c7a-633a-4b11-94ef-94312d425f12",
  "firstName": "John",
  "lastName": "Doe",
  "email": "john@example.com",
  "status": "ACTIVE",
  "roles": ["USER"],
  "createdAt": "2026-12-03T14:30:00Z"
}
```

---

## 2. Login — `POST /api/v1/auth/login` (Public)

- **Headers**: `Cache-Control: no-store`, `Pragma: no-cache`
- **Errors**: `401 Unauthorized` (generic `"Invalid authentication credentials"`), `403 Forbidden` (disabled/locked after password verification), `429 Too Many Requests` (`Retry-After`).

**Request**
```json
{
  "email": "john@example.com",
  "password": "correct horse battery staple"
}
```

**Response (`200 OK`)**
```json
{
  "accessToken": "<signed-rs256-jwt>",
  "refreshToken": "<opaque-256bit-token>",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

---

## 3. Refresh Token — `POST /api/v1/auth/refresh` (Valid Refresh Token)

- Atomically rotates the refresh token (`SELECT ... FOR UPDATE`), preserves the 7-day family expiration, and revokes the entire family if token reuse is detected.
- **Headers**: `Cache-Control: no-store`, `Pragma: no-cache`

**Request**
```json
{
  "refreshToken": "<opaque-256bit-token>"
}
```

**Response (`200 OK`)**: Same payload as Login.

---

## 4. Logout — `POST /api/v1/auth/logout` (Valid Refresh Token or Bearer JWT)

- Idempotently revokes the supplied refresh token's family (or all user sessions if called authenticated without a body). Rejects cross-user revocation with `403 Forbidden`.
- **Response**: `204 No Content`.

---

## 5. Change Password — `POST /api/v1/auth/change-password` (Authenticated)

- Verifies current password, validates new password policy, updates hash, and revokes all refresh token families for the user.
- **Response**: `204 No Content`.

---

## 6. Current User Profile — `GET /api/v1/users/me` (Authenticated)

**Response (`200 OK`)**
```json
{
  "id": "b62f8c7a-633a-4b11-94ef-94312d425f12",
  "firstName": "John",
  "lastName": "Doe",
  "email": "john@example.com",
  "status": "ACTIVE",
  "roles": ["USER"],
  "lastLoginAt": "2026-12-03T14:35:00Z",
  "createdAt": "2026-12-03T14:30:00Z"
}
```

---

## 7. Admin User Listing — `GET /api/v1/admin/users?page=0&size=20` (`ADMIN` Role)

- Returns `PagedResponse<AdminUserSummaryResponse>` with minimal fields (never `passwordHash`).

---

## 8. Error Response Format (RFC 9457 `ProblemDetail`)

```json
{
  "type": "about:blank",
  "title": "Unauthorized",
  "status": 401,
  "detail": "Invalid authentication credentials",
  "instance": "/api/v1/auth/login",
  "correlationId": "f2a4c910-38d1-4a7d-a91a-95d7e8d21b60",
  "timestamp": "2026-12-03T14:35:00Z"
}
```
