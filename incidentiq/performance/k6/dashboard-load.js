import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, PROJECT_ID } from './common/config.js';
import { authHeaders, loginBearerToken } from './common/authentication.js';

export const options = {
  vus: Number(__ENV.VUS || 40),
  duration: __ENV.DURATION || '2m',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<200', 'p(99)<400'],
  },
};

export function setup() {
  return { token: loginBearerToken() };
}

export default function (data) {
  const res = http.get(`${BASE_URL}/api/v1/projects/${PROJECT_ID}/dashboard/overview?range=24h`, {
    headers: authHeaders(data.token),
  });
  check(res, { 'dashboard overview 200': (r) => r.status === 200 });
  sleep(0.15);
}
