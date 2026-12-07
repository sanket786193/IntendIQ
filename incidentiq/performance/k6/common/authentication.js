import http from 'k6/http';
import { check } from 'k6';
import { BASE_URL, USER_EMAIL, USER_PASSWORD } from './config.js';

export function loginBearerToken() {
  if (__ENV.JWT_TOKEN) {
    return __ENV.JWT_TOKEN;
  }
  const res = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({ email: USER_EMAIL, password: USER_PASSWORD }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  check(res, { 'auth login succeeded': (r) => r.status === 200 });
  return res.json('accessToken');
}

export function authHeaders(token) {
  return {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json',
  };
}
