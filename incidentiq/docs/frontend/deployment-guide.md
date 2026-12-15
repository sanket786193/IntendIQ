# Deployment guide

For local development follow the repository README to supply PostgreSQL, RSA JWT keys, HMAC material and Kafka. Use the dev profile. Start the infrastructure from incidentiq using docker compose up -d postgres kafka. Set the database environment to match and start Spring using the Maven wrapper. Use unique secrets outside source control. From frontend run npm ci then npm run dev. Visit http://localhost:5173/register. The Vite proxy forwards /api to localhost port 8080.

Production uses compose.prod.yml with the existing edge proxy and internal backend. Configure the environment and key mounts per the deployment guide. Run docker compose -f compose.prod.yml config --quiet then docker compose -f compose.prod.yml up -d --build. Both edge proxy variants use frontend port 8080. Upgrade the proxy configuration and frontend image together. TLS is required for exposed credentials.

The multi-stage Dockerfile installs the lockfile, checks TypeScript, builds and copies dist into an unprivileged Nginx container. Verify /healthz, a nested SPA route, the server API and a reconnecting event stream. Cache only fingerprinted assets. A standalone frontend container needs backend DNS on its Docker network.
