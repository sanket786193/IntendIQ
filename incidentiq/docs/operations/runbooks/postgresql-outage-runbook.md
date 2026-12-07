# Runbook: PostgreSQL Unavailable or Slow Connections

## Impact
- PostgreSQL is the authoritative source of truth for logs, incidents, detection state, and outbox.
- `/actuator/health/readiness` drops to `DOWN` (`db` probe fails), stopping load-balancer traffic routing.

## Recovery Steps
1. Verify container health (`docker compose ps postgres`) and `pg_isready`.
2. Inspect disk space, WAL growth, and active locks (`pg_locks`).
3. Confirm HikariCP connection-timeout (`5000ms`) prevents indefinite request thread starvation.
4. Once PostgreSQL recovers, `/actuator/health/readiness` returns `UP` and `OutboxPublishCoordinator` resumes pending events automatically.
