import http from 'k6/http';
import { check, sleep } from 'k6';
import { API_KEY, BASE_URL, DEFAULT_THRESHOLDS, PROJECT_ID } from './common/config.js';
import { authHeaders, loginBearerToken } from './common/authentication.js';

export const options = {
  scenarios: {
    ingestion: { executor: 'constant-vus', vus: 8, duration: '3m', exec: 'ingestLogs' },
    dashboard_users: { executor: 'constant-vus', vus: 20, duration: '3m', exec: 'browseDashboard' },
  },
  thresholds: DEFAULT_THRESHOLDS,
};

export function setup() {
  return { token: loginBearerToken() };
}

export function ingestLogs() {
  const res = http.post(
    `${BASE_URL}/api/v1/logs/ingest`,
    JSON.stringify({
      eventId: `k6-mix-${__VU}-${__ITER}-${Date.now()}`,
      environment: 'PRODUCTION',
      level: 'INFO',
      message: 'Mixed workload event',
      occurredAt: new Date().toISOString(),
    }),
    { headers: { 'Content-Type': 'application/json', 'X-IncidentIQ-API-Key': API_KEY } }
  );
  check(res, { 'ingest accepted': (r) => r.status === 201 || r.status === 200 });
  sleep(0.1);
}

export function browseDashboard(data) {
  const res = http.get(`${BASE_URL}/api/v1/projects/${PROJECT_ID}/dashboard/overview?range=24h`, {
    headers: authHeaders(data.token),
  });
  check(res, { 'dashboard ok': (r) => r.status === 200 });
  sleep(0.5);
}
