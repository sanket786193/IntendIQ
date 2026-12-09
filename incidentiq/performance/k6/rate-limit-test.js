import http from 'k6/http';
import { check } from 'k6';
import { BASE_URL, PROJECT_ID } from './common/config.js';
import { authHeaders, loginBearerToken } from './common/authentication.js';

export const options = {
  vus: 5,
  iterations: 200,
};

export function setup() {
  return { token: loginBearerToken() };
}

export default function (data) {
  const res = http.get(`${BASE_URL}/api/v1/projects/${PROJECT_ID}`, {
    headers: authHeaders(data.token),
  });
  check(res, {
    'valid status 200 or 429': (r) => r.status === 200 || r.status === 429,
    'rate limit header present': (r) => r.headers['X-Ratelimit-Remaining'] !== undefined || r.status === 429,
  });
}
