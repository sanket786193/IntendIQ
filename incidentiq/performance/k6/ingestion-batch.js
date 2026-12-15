import http from 'k6/http';
import { check, sleep } from 'k6';
import { API_KEY, BASE_URL } from './common/config.js';
import { recordOutcome } from './common/metrics.js';

const BATCH_SIZE = Number(__ENV.BATCH_SIZE || 100);

export const options = {
  vus: Number(__ENV.VUS || 10),
  duration: __ENV.DURATION || '2m',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500', 'p(99)<1200'],
  },
};

export default function () {
  const now = new Date().toISOString();
  const logs = Array.from({ length: BATCH_SIZE }, (_, idx) => ({
    eventId: `k6-batch-${__VU}-${__ITER}-${idx}-${Date.now()}`,
    level: idx % 20 === 0 ? 'ERROR' : 'INFO',
    message: `Order pipeline batch event idx=${idx}`,
    loggerName: 'com.example.orders.OrderProcessor',
    occurredAt: now,
  }));

  const res = http.post(
    `${BASE_URL}/api/v1/logs/ingest/batch`,
    JSON.stringify({ batchId: `k6-${__VU}-${__ITER}-${Date.now()}`, logs }),
    {
      headers: { 'Content-Type': 'application/json', 'X-IncidentIQ-API-Key': API_KEY },
    },
  );
  recordOutcome(res, BATCH_SIZE);
  check(res, { 'batch ingested 200': (r) => r.status === 200 });
  sleep(0.1);
}
