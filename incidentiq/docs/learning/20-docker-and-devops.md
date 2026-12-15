# 20 docker and devops

[Contents](README.md) · [21 testing mastery](21-testing-mastery.md) →

An image packages code and runtime. A container executes an image with runtime settings. Named volumes outlive container replacement. Read [compose.yml](../../compose.yml) separately from [compose.prod.yml](../../compose.prod.yml). The latter uses prod, a reverse proxy, frontend, backend, pgvector on PostgreSQL 16, Kafka 3.8.1 and Redis 7.4. Inspect edge, internal and outbound network membership. Optional observability adds Prometheus, Grafana, collector and Tempo. The ai profile provides Ollama. A single host remains one failure domain.

[nginx.conf](../../frontend/nginx.conf) handles static routing. The outer proxy defaults to http-only.conf via NGINX_CONF. Selecting the TLS configuration requires certificates and domain setup. A mapped port 443 is insufficient. Check /healthz for proxy health separately from backend readiness. Verify public monitoring restrictions and SSE through the actual edge.

Inspect [preflight.sh](../../scripts/deployment/preflight.sh), [deploy.sh](../../scripts/deployment/deploy.sh) and [smoke-test.sh](../../scripts/deployment/smoke-test.sh). Use verified immutable images, a recent restore-tested backup and compatible Flyway changes. Check bounded health, synthetic business requests and delayed work before recording success. The smoke script tests a page, readiness, Prometheus exposure and anonymous projects. It does not demonstrate incident creation. The release workflow has registry push steps before later scanning. Review promotion policy before using a published tag.

### Why use two Java stages?

[Dockerfile](../../Dockerfile) · The JDK builds the JAR and a JRE runs it. Runtime uses a dedicated user and copies a SNAPSHOT artifact.

**Try it** — Does the Docker build run release tests? Write a counterexample before reading the answer key.

### What runs the SPA in production?

[Dockerfile](../../frontend/Dockerfile) · Node builds static assets and Nginx serves the output. npm ci uses the lockfile and the build script type-checks.

**Try it** — Can a bundled variable remain secret? Write a counterexample before reading the answer key.

### Where is the network edge?

[compose.prod.yml](../../compose.prod.yml) · The proxy publishes HTTP and HTTPS with loopback defaults. Infrastructure services use container networking and named storage.

**Try it** — Does this imply a public deployment? Write a counterexample before reading the answer key.

### Why disable proxy buffering?

[default.conf](../../infra/nginx/default.conf) · SSE messages must reach clients incrementally. Long read timeouts allow quiet intervals between heartbeat writes.

**Try it** — What else can delay a stream? Write a counterexample before reading the answer key.

### What separates compile from verification?

[ci.yml](../../../.github/workflows/ci.yml) · Maven verify runs later lifecycle checks beyond compilation. Frontend testing and scanning are separate jobs.

**Try it** — Does frontend lint imply ESLint coverage? Write a counterexample before reading the answer key.

### Does the release job actually deploy?

[release.yml](../../../.github/workflows/release.yml) · The production step reports metadata and checks configuration. Build and registry instructions exist separately from host rollout.

**Try it** — What if the host secret is missing? Write a counterexample before reading the answer key.

### What is stronger than a dump checksum?

[verify-backup.sh](../../scripts/backup/verify-backup.sh) · An isolated test restore exercises database reconstruction. Listing the archive alone cannot prove rows can be read.

**Try it** — What would you verify for pgvector? Write a counterexample before reading the answer key.

### What does rollback replace?

[rollback.sh](../../scripts/deployment/rollback.sh) · The script targets application images and checks health and smoke behavior. Persistent database schema remains at its migrated version.

**Try it** — What if old code cannot read the schema? Write a counterexample before reading the answer key.
