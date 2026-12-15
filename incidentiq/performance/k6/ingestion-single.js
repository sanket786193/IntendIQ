import http from 'k6/http';
import { check, sleep } from 'k6';
import { API_KEY, BASE_URL } from './common/config.js';
import { recordOutcome } from './common/metrics.js';

export const options = {
  vus: Number(__ENV.VUS || 20),
  duration: __ENV.DURATION || '2m',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<250', 'p(99)<500'],
  },
};

export default function () {
  const payload = JSON.stringify({
    eventId: `k6-single-${__VU}-${__ITER}-${Date.now()}`,
    environment: 'PRODUCTION',
    level: __ITER % 10 === 0 ? 'ERROR' : 'INFO',
    message: `Checkout payment latency sample iter=${__ITER}`,
    loggerName: 'com.example.checkout.PaymentController',
    occurredAt: new Date().toISOString(),
  });
  const res = http.post(`${BASE_URL}/api/v1/logs/ingest`, payload, {
    headers: { 'Content-Type': 'application/json', 'X-IncidentIQ-API-Key': API_KEY },
  });
  recordOutcome(res, 1);
  check(res, { 'ingested 201/200': (r) => r.status === 201 || r.status === 200 });
  sleep(0.05);
}
