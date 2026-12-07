import http from 'k6/http';
import { check } from 'k6';
import { BASE_URL, PROJECT_ID } from './common/config.js';
import { authHeaders, loginBearerToken } from './common/authentication.js';

export const options = {
  stages: [
    { duration: '15s', target: 20 },
    { duration: '30s', target: 300 },
    { duration: '1m', target: 20 },
    { duration: '15s', target: 0 },
  ],
};

export function setup() {
  return { token: loginBearerToken() };
}

export default function (data) {
  const res = http.get(`${BASE_URL}/api/v1/projects/${PROJECT_ID}/dashboard/overview?range=24h`, {
    headers: authHeaders(data.token),
  });
  check(res, {
    'graceful handling (200/429/503)': (r) => r.status === 200 || r.status === 429 || r.status === 503,
  });
}
