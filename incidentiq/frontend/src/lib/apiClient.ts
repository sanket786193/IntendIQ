import type { AuthTokens, ProblemDetail } from '@/types/api';

export const apiBase = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
const TOKEN_STORAGE_KEY = 'iiq_auth_tokens';
const DEFAULT_REQUEST_TIMEOUT_MS = 15_000;

export class ApiError extends Error {
  readonly status: number;
  readonly problem?: ProblemDetail;
  readonly retryAfterSeconds?: number;

  constructor(status: number, message: string, problem?: ProblemDetail, retryAfterSeconds?: number) {
    super(message);
    this.status = status;
    this.problem = problem;
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

let accessToken = '';
export const tokenStore = {
  get(): AuthTokens | null {
    try {
      const raw = sessionStorage.getItem(TOKEN_STORAGE_KEY);
      return raw ? { ...(JSON.parse(raw) as AuthTokens), accessToken } : null;
    } catch {
      return null;
    }
  },
  set(tokens: AuthTokens | null) {
    accessToken = tokens?.accessToken || '';
    try {
      if (!tokens) {
        sessionStorage.removeItem(TOKEN_STORAGE_KEY);
      } else {
        sessionStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify({ ...tokens, accessToken: undefined }));
      }
    } catch {
      // Ignore storage restricted frames
    }
  },
};

let refreshPromise: Promise<string | null> | null = null;
let onUnauthorizedHandler: (() => void) | null = null;
let onDegradedStatusHandler: ((status: number | null, retryAfterSeconds?: number) => void) | null = null;

export function setOnUnauthorizedHandler(handler: (() => void) | null) {
  onUnauthorizedHandler = handler;
}

export function setOnDegradedStatusHandler(
  handler: ((status: number | null, retryAfterSeconds?: number) => void) | null,
) {
  onDegradedStatusHandler = handler;
}

export async function refreshAccessTokenSingleFlight(): Promise<string | null> {
  if (refreshPromise) {
    return refreshPromise;
  }
  const current = tokenStore.get();
  if (!current?.refreshToken) {
    return null;
  }

  refreshPromise = (async () => {
    try {
      const res = await fetch(apiBase + '/api/v1/auth/refresh', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: current.refreshToken }),
        signal: AbortSignal.timeout(DEFAULT_REQUEST_TIMEOUT_MS),
      });
      if (tokenStore.get()?.refreshToken !== current.refreshToken) return null;
      if (!res.ok) {
        tokenStore.set(null);
        onUnauthorizedHandler?.();
        return null;
      }
      const next = (await res.json()) as AuthTokens;
      if (tokenStore.get()?.refreshToken !== current.refreshToken) return null;
      tokenStore.set(next);
      return next.accessToken;
    } catch {
      if (tokenStore.get()?.refreshToken !== current.refreshToken) return null;
      tokenStore.set(null);
      onUnauthorizedHandler?.();
      return null;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

async function parseError(res: Response): Promise<ApiError> {
  const retryHeader = res.headers.get('Retry-After');
  const retryAfterSeconds = retryHeader && /^\d+$/.test(retryHeader) ? Number(retryHeader) : undefined;
  try {
    const data = (await res.json()) as ProblemDetail;
    const baseDetail = data.detail || data.title || `HTTP ${res.status}`;
    const fieldMap = data.errors ?? data.fieldErrors;
    const fieldEntries = fieldMap
      ? Object.entries(fieldMap)
          .filter(([, msg]) => Boolean(msg))
          .map(([field, msg]) => `${field}: ${msg}`)
      : [];
    const detailWithFields =
      fieldEntries.length > 0 ? `${baseDetail} (${fieldEntries.join('; ')})` : baseDetail;
    const friendly =
      res.status === 409
        ? `Conflict: ${detailWithFields} Refresh the resource and retry.`
        : res.status === 429 || res.status === 503
          ? `${detailWithFields}${retryAfterSeconds ? ` (retry after ${retryAfterSeconds}s)` : ''}`
          : detailWithFields;
    return new ApiError(res.status, friendly, data, retryAfterSeconds);
  } catch {
    return new ApiError(res.status, `HTTP ${res.status} ${res.statusText}`, undefined, retryAfterSeconds);
  }
}

async function fetchWithBoundedTimeout(
  path: string,
  init: RequestInit,
  timeoutMs: number,
): Promise<Response> {
  const controller = new AbortController();
  const timeoutId = globalThis.setTimeout(() => controller.abort(), timeoutMs);
  const callerSignal = init.signal;
  const onAbort = () => controller.abort();
  if (callerSignal) {
    if (callerSignal.aborted) {
      controller.abort();
    } else {
      callerSignal.addEventListener('abort', onAbort, { once: true });
    }
  }
  try {
    return await fetch(apiBase + path, { ...init, signal: controller.signal });
  } finally {
    globalThis.clearTimeout(timeoutId);
    callerSignal?.removeEventListener('abort', onAbort);
  }
}

export async function apiRequest<T>(
  path: string,
  options: RequestInit & { skipAuth?: boolean; retryOn401?: boolean; timeoutMs?: number } = {},
): Promise<T> {
  const {
    skipAuth = false,
    retryOn401 = true,
    timeoutMs = DEFAULT_REQUEST_TIMEOUT_MS,
    headers,
    ...init
  } = options;
  const method = (init.method || 'GET').toUpperCase();
  const isSafeIdempotentRead = method === 'GET' || method === 'HEAD';
  const reqHeaders = new Headers(headers);

  if (!(init.body instanceof FormData) && !reqHeaders.has('Content-Type') && init.body !== undefined) {
    reqHeaders.set('Content-Type', 'application/json');
  }
  reqHeaders.set('X-Correlation-Id', crypto.randomUUID());

  if (!skipAuth) {
    const tokens = tokenStore.get();
    if (tokens?.refreshToken && !tokens.accessToken) {
      const token = await refreshAccessTokenSingleFlight();
      if (!token) throw new ApiError(401, 'Session expired');
      reqHeaders.set('Authorization', 'Bearer ' + token);
    } else if (tokens?.accessToken) {
      reqHeaders.set('Authorization', `Bearer ${tokens.accessToken}`);
    }
  }

  let res = await fetchWithBoundedTimeout(path, { ...init, headers: reqHeaders }, timeoutMs);

  // Single bounded retry strictly for idempotent reads encountering transient gateway errors
  if (isSafeIdempotentRead && (res.status === 502 || res.status === 503 || res.status === 504)) {
    res = await fetchWithBoundedTimeout(path, { ...init, headers: reqHeaders }, timeoutMs);
  }

  if (res.status === 401 && !skipAuth && retryOn401) {
    const live = tokenStore.get()?.accessToken;
    const renewed =
      live && reqHeaders.get('Authorization') !== 'Bearer ' + live
        ? live
        : await refreshAccessTokenSingleFlight();
    if (renewed && isSafeIdempotentRead) {
      reqHeaders.set('Authorization', `Bearer ${renewed}`);
      res = await fetchWithBoundedTimeout(path, { ...init, headers: reqHeaders }, timeoutMs);
    }
  }

  if (res.status === 429 || res.status === 503) {
    const retryHeader = res.headers.get('Retry-After');
    onDegradedStatusHandler?.(res.status, retryHeader ? Number(retryHeader) : undefined);
  } else if (res.ok) {
    onDegradedStatusHandler?.(null);
  }

  if (!res.ok) {
    throw await parseError(res);
  }

  if (res.status === 204) {
    return undefined as T;
  }

  const text = await res.text();
  return text ? (JSON.parse(text) as T) : (undefined as T);
}
