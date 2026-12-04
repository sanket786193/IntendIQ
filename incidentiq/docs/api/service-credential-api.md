# Service Credential APIs (Phase 03)

| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/v1/projects/{projectId}/services/{serviceId}/credentials` | `OWNER`, `MAINTAINER` | Returns `apiKey` **once** (`201 Created`, `Cache-Control: no-store`); enforces active limit (`5`) |
| `GET` | `/api/v1/projects/{projectId}/services/{serviceId}/credentials` | Project member | Returns `maskedKey` (`iiq_prod_ab12****`) only; never plaintext or hashes |
| `POST` | `/api/v1/projects/{projectId}/services/{serviceId}/credentials/{credentialId}/rotate` | `OWNER`, `MAINTAINER` | Atomically revokes old key and returns new `apiKey` **once** (`Cache-Control: no-store`) |
| `POST` | `/api/v1/projects/{projectId}/services/{serviceId}/credentials/{credentialId}/revoke` | `OWNER`, `MAINTAINER` | Idempotently revokes credential (`204 No Content`) |

## Example Creation Response (`201 Created`)

```json
{
  "credentialId": "7f3a1b9c-4e21-4a98-b5e2-112233445566",
  "serviceId": "9a8b7c6d-5e4f-3210-abcd-ef0123456789",
  "name": "Production ingestion key",
  "apiKey": "iiq_prod_ab12cd34ef56.<256-bit-secret>",
  "maskedKey": "iiq_prod_ab12****",
  "status": "ACTIVE",
  "expiresAt": "2027-03-03T15:10:00Z",
  "createdAt": "2026-12-03T15:10:00Z"
}
```
