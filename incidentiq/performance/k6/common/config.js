export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
export const API_KEY = __ENV.INGEST_API_KEY || '';
export const PROJECT_ID = __ENV.PROJECT_ID || '';
export const SERVICE_ID = __ENV.SERVICE_ID || '';
export const USER_EMAIL = __ENV.USER_EMAIL || '';
export const USER_PASSWORD = __ENV.USER_PASSWORD || '';

export const DEFAULT_THRESHOLDS = {
  http_req_failed: ['rate<0.01'],
  http_req_duration: ['p(95)<500', 'p(99)<1000'],
};
