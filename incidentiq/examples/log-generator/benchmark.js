import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

const eventsSubmitted = new Counter('incidentiq_benchmark_events_submitted');

export const options = {
  scenarios: {
    batch_ingestion: {
      executor: 'constant-vus',
      vus: __ENV.VUS ? parseInt(__ENV.VUS, 10) : 8,
      duration: __ENV.DURATION || '30s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<250'],
  },
};

const BASE_URL = __ENV.INCIDENTIQ_BASE_URL || 'http://localhost:8080';
const API_KEY = __ENV.INCIDENTIQ_API_KEY;
const BATCH_SIZE = __ENV.BATCH_SIZE ? parseInt(__ENV.BATCH_SIZE, 10) : 100;

export default function () {
  if (!API_KEY) {
    throw new Error('INCIDENTIQ_API_KEY must be provided via environment variable');
  }

  const now = new Date().toISOString();
  const logs = [];
  for (let i = 0; i < BATCH_SIZE; i++) {
    logs.push({
      eventId: `k6-vu${__VU}-iter${__ITER}-${i}`,
      level: i % 10 === 0 ? 'ERROR' : 'INFO',
      message: `Benchmark log event vu=${__VU} iter=${__ITER} seq=${i}`,
      traceId: '4bf92f3577b34da6a3ce929d0e0e4736',
      correlationId: `corr-vu-${__VU}-${__ITER}`,
      serviceVersion: '1.0.0',
      occurredAt: now,
      attributes: {
        eventCategory: 'HTTP_REQUEST_COMPLETED',
        requestId: `k6-req-${__VU}-${__ITER}-${i}`,
        httpStatus: i % 10 === 0 ? 500 : 200,
        durationMs: i % 15 === 0 ? 2500 : 12 + (i % 50),
      },
    });
  }

  const payload = JSON.stringify({
    batchId: `k6-batch-${__VU}-${__ITER}`,
    logs,
  });

  const res = http.post(`${BASE_URL}/api/v1/logs/ingest/batch`, payload, {
    headers: {
      'Content-Type': 'application/json',
      'X-IncidentIQ-API-Key': API_KEY,
    },
  });

  eventsSubmitted.add(BATCH_SIZE);

  check(res, {
    'status is 200': (r) => r.status === 200,
    'all events inserted': (r) => {
      try {
        return JSON.parse(r.body).inserted === BATCH_SIZE;
      } catch (_) {
        return false;
      }
    },
  });
}
