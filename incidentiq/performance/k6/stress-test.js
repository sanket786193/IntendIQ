import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, PROJECT_ID } from './common/config.js';
import { authHeaders, loginBearerToken } from './common/authentication.js';

export const options = {
  stages: [
    { duration: '1m', target: 50 },
    { duration: '2m', target: 150 },
    { duration: '2m', target: 250 },
    { duration: '1m', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(99)<2000'],
  },
};

export function setup() {
  return { token: loginBearerToken() };
}

export default function (data) {
  const res = http.get(`${BASE_URL}/api/v1/projects/${PROJECT_ID}/incidents?size=20`, {
    headers: authHeaders(data.token),
  });
  check(res, {
    'no 5xx crashes': (r) => r.status < 500 || r.status === 503,
  });
  sleep(0.1);
}
