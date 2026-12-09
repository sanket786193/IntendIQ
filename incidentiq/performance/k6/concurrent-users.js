import http from 'k6/http';
import { check, sleep } from 'k6';
import { BASE_URL, DEFAULT_THRESHOLDS, PROJECT_ID } from './common/config.js';
import { authHeaders, loginBearerToken } from './common/authentication.js';

export const options = {
  stages: [
    { duration: '30s', target: 50 },
    { duration: '2m', target: 100 },
    { duration: '30s', target: 0 },
  ],
  thresholds: DEFAULT_THRESHOLDS,
};

export function setup() {
  return { token: loginBearerToken() };
}

export default function (data) {
  const headers = authHeaders(data.token);
  const responses = http.batch([
    ['GET', `${BASE_URL}/api/v1/projects/${PROJECT_ID}/dashboard/overview?range=24h`, null, { headers }],
    ['GET', `${BASE_URL}/api/v1/projects/${PROJECT_ID}/incidents?size=20`, null, { headers }],
    ['GET', `${BASE_URL}/api/v1/notifications/unread-count?projectId=${PROJECT_ID}`, null, { headers }],
  ]);
  check(responses[0], { 'overview 200': (r) => r.status === 200 });
  check(responses[1], { 'incidents 200': (r) => r.status === 200 });
  check(responses[2], { 'unread 200': (r) => r.status === 200 });
  sleep(1);
}
