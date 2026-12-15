# Security Policy

## Reporting a Vulnerability

If you discover a security vulnerability in IncidentIQ, please report it privately to the repository maintainer rather than opening a public GitHub issue with exploit details.

## Implemented Security Controls

- **Authentication**: Argon2id password hashing, RS256 asymmetric JWT access tokens (`iss`/`aud`/`exp` validated), atomic refresh token rotation with reuse-triggered family revocation.
- **Machine-to-Machine Ingestion**: Isolated `@Order(1)` Spring Security filter chain using HMAC-SHA-256 hashed `X-IncidentIQ-API-Key` credentials (`iiq_<env>_<keyId>.<secret>`).
- **Multi-Tenant Isolation**: Fail-closed project RBAC (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`), project-scoped SQL/pgvector/Redis keys, and SSE membership revalidation.
- **Secret Protection**: AES-256-GCM encryption for notification integration URLs and webhook signing secrets; automatic redaction of credentials in logs, audit metadata, and LLM contexts.
- **SSRF & Injection Protection**: DNS-validated HTTPS webhook URL validator (`Redirect.NEVER`), bound SQL/JDBC parameters, LIKE wildcard escaping, prompt-injection sanitization, and 9-stage AI output evidence validation.
- **Production Guardrails**: `ProductionConfigurationValidator` refuses startup in `prod` profile if DB/Redis/HMAC secrets, JWT RSA keys, or CORS allowlists are missing or insecure.
