import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, DEFAULT_THRESHOLDS, PROJECT_ID } from './common/config.js';
import { authHeaders, loginBearerToken } from './common/authentication.js';

export const options = {
  vus: Number(__ENV.VUS || 15),
  duration: __ENV.DURATION || '2m',
  thresholds: DEFAULT_THRESHOLDS,
};

export function setup() {
  return { token: loginBearerToken() };
}

export default function (data) {
  const res = http.get(
    `${BASE_URL}/api/v1/projects/${PROJECT_ID}/logs?level=ERROR&size=50`,
    { headers: authHeaders(data.token) }
  );
  check(res, { 'log search 200': (r) => r.status === 200 });
  sleep(0.25);
}
