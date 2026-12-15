# IncidentIQ Nginx Reverse Proxy & TLS Guide

## Files

- `nginx.conf`: Worker, gzip, correlation-ID access log, and 15 MiB upload limits (`client_max_body_size 15m`).
- `default.conf`: Production HTTPS reverse proxy with HTTP-to-HTTPS redirect (`301`), TLS 1.2/1.3, HSTS, security headers, SSE unbuffered streaming (`/api/`), `/actuator/health*` allowlist, and explicit `403` blocks on `/actuator/prometheus`, `/actuator/metrics`, `/v3/api-docs`, and `/swagger-ui`.
- `http-only.conf`: Local HTTP-only reverse proxy for Docker Compose validation when TLS certificates are not yet mounted.

## TLS Certificate Provisioning (Let's Encrypt / Certbot)

1. Point your DNS `A` record (`incidentiq.yourdomain.com`) to the host public IP and ensure ports `80` and `443` are open.
2. Temporarily start Nginx with `http-only.conf` (or webroot `/var/www/certbot`) so ACME HTTP-01 challenges succeed:
   ```bash
   sudo certbot certonly --webroot \
     -w /var/www/certbot \
     -d incidentiq.yourdomain.com \
     --email ops@yourdomain.com --agree-tos --non-interactive
   ```
3. Mount or copy the issued certificates into `infra/nginx/certs/`:
   - `/etc/letsencrypt/live/incidentiq.yourdomain.com/fullchain.pem` -> `infra/nginx/certs/fullchain.pem`
   - `/etc/letsencrypt/live/incidentiq.yourdomain.com/privkey.pem` -> `infra/nginx/certs/privkey.pem`
4. Switch `NGINX_CONF=./infra/nginx/default.conf` in `.env` and reload Nginx:
   ```bash
   docker compose -f compose.prod.yml exec reverse-proxy nginx -t
   docker compose -f compose.prod.yml exec reverse-proxy nginx -s reload
   ```
5. Automate renewal via systemd timer or cron (`certbot renew --deploy-hook "docker compose -f /opt/incidentiq/compose.prod.yml exec -T reverse-proxy nginx -s reload"`).
