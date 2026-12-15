# Production Deployment & CI/CD Verification Report (`1.0.0-rc1`)

- **Container Packaging**:
  - Updated [Dockerfile](file:///c:/Second-Project/incidentiq/incidentiq/Dockerfile) line 24 from `/*-SNAPSHOT.jar` to `/incidentiq-*.jar` so Maven `1.0.0-rc1` & `1.0.0` JAR builds package cleanly without breaking multi-stage Docker copies.
  - [pom.xml](file:///c:/Second-Project/incidentiq/incidentiq/pom.xml) repackaged `target/incidentiq-1.0.0-rc1.jar` cleanly via `spring-boot:repackage`.
  - [frontend/Dockerfile](file:///c:/Second-Project/incidentiq/incidentiq/frontend/Dockerfile) serves production static SPA over unprivileged Nginx `:8080`, copying `public/` assets (`favicon.svg`, `og-preview.svg`, `robots.txt`, `sitemap.xml`, `screenshots/*.png`).
- **Compose & Reverse Proxy**:
  - [compose.prod.yml](file:///c:/Second-Project/incidentiq/incidentiq/compose.prod.yml) isolates stateful services on `internal` Docker network with `read_only`/non-root hardened configs and [infra/nginx/default.conf](file:///c:/Second-Project/incidentiq/incidentiq/infra/nginx/default.conf) sets TLSv1.2/1.3, HSTS, strict CSP, unbuffered SSE (`/api/`), and `403` blocks on external `/actuator` & `/swagger-ui`.
  - Production profile (`application-prod.yml`) keeps `incidentiq.demo.enabled: false`, `springdoc.*.enabled: false`, and fail-fast `ProductionConfigurationValidator` enforcement.
- **GitHub Actions (`.github/workflows/ci.yml` & `release.yml`)**:
  - Validated YAML & scripts locally; note live workflow runs on GitHub Runners and `docker build` remain **not executed locally** due to offline host Docker daemon.
- **Public Cloud Deployment**: No paid cloud VM was provisioned without authorization (`NOT_PROVISIONED`). Single-host Docker Compose pricing & VM guidance documented in [cloud-deployment-guide.md](file:///c:/Second-Project/incidentiq/incidentiq/docs/deployment/cloud-deployment-guide.md).
