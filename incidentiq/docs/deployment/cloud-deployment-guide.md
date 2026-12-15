# IncidentIQ Cloud Deployment & Infrastructure Sizing Guide

- **Target Architecture**: Single-Host Docker Compose (`compose.prod.yml`) — suitable for personal portfolio hosting and technical demonstrations (**not multi-node HA**).
- **Pricing Verification Date**: 2026-12-08 (verified via official provider pricing pages; subject to regional tax/VAT and usage).

---

## 1. Provider Evaluation & Verified Pricing

| Option | Representative Tier | Verified Specs | Verified Monthly Cost | Pgvector / Kafka Support | Recommendation |
|---|---|---|---|---|---|
| **Hetzner Cloud (VM)** | `CX33` (EU) / `CPX32` (Global) | 4 vCPU, 8 GB RAM, 80–160 GB NVMe | `€8.99/mo` (`CX33`, excl. VAT + ~`€0.50` IPv4) / `€30.49/mo` (`CPX32`, excl. VAT) | Full (`compose.prod.yml` runs `pgvector/pgvector:pg16`, Kafka, Redis) | **Best cost-performance VM** for self-hosted Docker Compose |
| **AWS Lightsail (VM)** | 8 GB Linux Bundle | 2 vCPU, 8 GB RAM, 160 GB SSD, 5 TB transfer | `$40.00/mo` | Full (Docker Compose) | Predictable flat-rate AWS option |
| **DigitalOcean (VM)** | Basic Droplet 8 GB | 4 vCPU, 8 GB RAM, 160 GB SSD, 5 TB transfer | `$48.00/mo` (+20–30% for automated backups) | Full (Docker Compose) | Good DX; predictable flat-rate |
| **Oracle Cloud (OCI)** | Always Free Ampere A1 Arm | Up to 2 OCPUs, 12 GB RAM, 200 GB block storage, 10 TB egress | `$0/mo` (Always Free cap) | Full (ARM64 images supported) | Viable zero-cost option, **subject to capacity limits and 7-day idle (<20%) reclamation policy** |
| **Railway (PaaS)** | Pro Plan + usage | `$20/mo` workspace (includes `$20` credit) + `$20/vCPU/mo` + `$10/GB RAM/mo` | ~`$70–$110/mo` for 4 GB+ across Backend, Postgres, Kafka, Redis | Requires separate Kafka/pgvector services | Higher monthly cost than a single VM for stateful Kafka + pgvector |
| **Render (PaaS)** | Pro Workspace (`$25/mo`) + `2c-4g` (`$85/mo`) or `2c-8g` (`$135/mo`) | 2 CPU, 4–8 GB RAM per service + managed DB | `$110+/mo` (excluding external Kafka) | No built-in managed Kafka | Overkill/expensive for a single portfolio deployment |

**Recommended Initial Deployment**: One **4 vCPU / 8 GB RAM** Linux VM (e.g., Hetzner `CX33` or AWS Lightsail `$40/mo` / DigitalOcean `$48/mo`) running `compose.prod.yml`, with OpenAI API (`gpt-4o-mini` + `text-embedding-3-small`) or a separately hosted Ollama GPU instance.

---

## 2. Infrastructure Sizing by Workload

| Workload Component | Minimum (Core Stack) | Recommended (With Observability) | Memory Limit (`compose.prod.yml`) | Persistent Disk Required |
|---|---|---|---|---|
| **Nginx Reverse Proxy** | 0.25 vCPU / 64 MiB | 0.50 vCPU / 128 MiB | `128M` | TLS certs (`/etc/nginx/certs`) |
| **React Frontend (Nginx)** | 0.25 vCPU / 64 MiB | 0.50 vCPU / 128 MiB | `128M` | None (stateless image) |
| **Java 21 Spring Boot Backend** | 1 vCPU / 768 MiB | 2 vCPU / 1.5 GiB | `1536M` | None (JWT keys mounted `:ro`) |
| **PostgreSQL 16 + pgvector** | 1 vCPU / 512 MiB | 1–2 vCPU / 1–2 GiB | `1024M` | **Yes** (`incidentiq_pg_prod_data`, 20+ GiB SSD) |
| **Apache Kafka (KRaft)** | 0.5 vCPU / 768 MiB | 1 vCPU / 1 GiB | `1024M` | **Yes** (`incidentiq_kafka_prod_data`, 7d retention ~10+ GiB) |
| **Redis 7.4** | 0.25 vCPU / 256 MiB | 0.5 vCPU / 384 MiB | `384M` | **Yes** (`incidentiq_redis_prod_data`, AOF/RDB) |
| **Observability (`observability` profile)** | Disabled by default | 1 vCPU / 1.5 GiB (Prometheus, Tempo, OTel, Grafana) | Unbounded/shared | **Yes** (`prom`, `tempo`, `grafana` volumes) |
| **Local Ollama (`ai` profile)** | External OpenAI API (`0` local RAM) | Separate 8–16 GB RAM / GPU host (`llama3.2` + `nomic-embed-text`) | `6144M` | **Yes** (`incidentiq_ollama_prod_data`, 8+ GiB) |

> **Ollama Sizing Note**: Running local `llama3.2` + `nomic-embed-text` concurrently with Java + Postgres + Kafka + Redis requires **16 GB RAM** minimum or a dedicated Ollama host. On a 4 GB–8 GB VM, keep `INCIDENTIQ_AI_PROVIDER=openai` / `INCIDENTIQ_EMBEDDING_PROVIDER=openai` (or keep AI disabled with `INCIDENTIQ_AI_ENABLED=false`).
>
> **Environment Measurement Disclaimer**: Live container idle/load RSS could not be measured in this workstation audit because the local Docker Desktop daemon was offline (`BLOCKED`). Memory limits above reflect `compose.prod.yml` reservations and JVM `-XX:MaxRAMPercentage=75.0` constraints.

---

## 3. Network Security, DNS & HTTPS Setup

1. **Firewall (UFW / Cloud Security Group)**: Allow inbound TCP `22` (SSH restricted to admin IP), `80` (ACME + HTTPS redirect), and `443` (HTTPS) **only**. Never expose `5432` (PostgreSQL), `9092`/`29092` (Kafka), `6379` (Redis), or `8080` (Backend) publicly.
2. **JWT Key Generation** (on server, never committed to Git):
   ```bash
   mkdir -p keys && chmod 700 keys
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out keys/private.pem
   openssl rsa -pubout -in keys/private.pem -out keys/public.pem
   chmod 600 keys/private.pem && chmod 644 keys/public.pem
   ```
3. **DNS & TLS**: Point `A` record to VM IP, provision Let's Encrypt certs per [infra/nginx/README.md](../../infra/nginx/README.md), and set `NGINX_CONF=./infra/nginx/default.conf` in `.env`.
4. **Deployment Commands**:
   ```bash
   cp .env.example .env   # populate strong secrets & real CORS_ALLOWED_ORIGIN
   ./scripts/deployment/deploy.sh
   ```
5. **Cloud Deployment Verification Status**: `NOT_IMPLEMENTED` / `BLOCKED` (no cloud VM provisioned; no public domain or cloud credentials authorized).
