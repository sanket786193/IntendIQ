# Local Kafka Infrastructure Setup

## 1. Starting Services (`compose.yml`)

```powershell
cp .env.example .env
# Edit POSTGRES_PASSWORD and configure RSA keys in ./certs/
docker compose up -d
# Optional UI (localhost:8090):
docker compose --profile ui up -d
```

- **PostgreSQL**: `127.0.0.1:5432`
- **Apache Kafka (KRaft Single Broker)**: `127.0.0.1:9092` (host) and `kafka:29092` (internal Docker network)
- **Kafka UI (Optional `ui` profile)**: `127.0.0.1:8090`

## 2. Production Hardening Recommendations

The local KRaft container is strictly for development (`replication-factor=1`, plaintext localhost listener). Production deployments should enforce:
- Minimum **3 brokers**, `default.replication.factor=3`, `min.insync.replicas=2`.
- **TLS 1.3** broker-to-broker & client encryption (`SASL_SSL` with SCRAM-SHA-512 or OAuthBearer/mTLS).
- Least-privilege **Kafka ACLs** scoping IncidentIQ producer principals to `WRITE` on `incidentiq.*.v1` and consumer principals to `READ` on their assigned topics/groups.
- Private VPC/network isolation (no public internet broker exposure) and JMX/Prometheus broker lag/ISR alerts.
