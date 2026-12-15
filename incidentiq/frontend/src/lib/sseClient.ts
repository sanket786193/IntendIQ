import { apiBase, refreshAccessTokenSingleFlight, tokenStore } from '@/lib/apiClient';

export interface SseEventFrame {
  id?: string;
  event: string;
  data: string;
}

export interface ProjectSseConnectionOptions {
  projectId: string;
  onEvent: (frame: SseEventFrame) => void;
  onStatusChange?: (status: 'connecting' | 'connected' | 'reconnecting' | 'disconnected') => void;
}

/**
 * Fetch-based ReadableStream SSE client sending Authorization Bearer headers
 * cleanly (never exposing JWT tokens in URLs) with automatic token refresh & backoff reconnect.
 */
export function connectProjectSse(options: ProjectSseConnectionOptions): () => void {
  const controller = new AbortController();
  let stopped = false;
  let lastEventId: string | undefined;
  let attempt = 0;

  async function runLoop() {
    while (!stopped && !controller.signal.aborted) {
      const tokens = tokenStore.get();
      if (!tokens?.accessToken) {
        options.onStatusChange?.('disconnected');
        return;
      }

      options.onStatusChange?.(attempt === 0 ? 'connecting' : 'reconnecting');

      try {
        const headers: Record<string, string> = {
          Accept: 'text/event-stream',
          Authorization: `Bearer ${tokens.accessToken}`,
        };
        if (lastEventId) {
          headers['Last-Event-ID'] = lastEventId;
        }

        const res = await fetch(apiBase + `/api/v1/projects/${options.projectId}/events/stream`, {
          method: 'GET',
          headers,
          signal: controller.signal,
          cache: 'no-store',
        });

        if (res.status === 401) {
          const renewed = await refreshAccessTokenSingleFlight();
          if (!renewed) {
            options.onStatusChange?.('disconnected');
            return;
          }
          attempt++;
          continue;
        }

        if (!res.ok || !res.body) {
          throw new Error(`SSE HTTP ${res.status}`);
        }

        if (stopped) return;
        options.onStatusChange?.('connected');

        const reader = res.body.getReader();
        const decoder = new TextDecoder('utf-8');
        let buffer = '';

        while (!stopped) {
          const { value, done } = await reader.read();
          if (stopped) return;
          if (done) {
            break;
          }
          buffer += decoder.decode(value, { stream: true });
          buffer = buffer.replace(/\r\n/g, '\n');
          let boundaryIdx: number;
          while ((boundaryIdx = buffer.indexOf('\n\n')) >= 0) {
            const rawBlock = buffer.slice(0, boundaryIdx);
            buffer = buffer.slice(boundaryIdx + 2);
            const parsed = parseSseBlock(rawBlock);
            if (parsed) {
              attempt = 0;
              if (parsed.id) {
                lastEventId = parsed.id;
              }
              options.onEvent(parsed);
            }
          }
        }
      } catch {
        if (stopped || controller.signal.aborted) {
          options.onStatusChange?.('disconnected');
          return;
        }
      }

      attempt++;
      const delayMs = Math.min(30_000, 1000 * Math.pow(2, Math.min(5, attempt - 1)));
      options.onStatusChange?.('reconnecting');
      await sleep(delayMs, controller.signal);
    }
  }

  void runLoop();

  return () => {
    stopped = true;
    controller.abort();
    options.onStatusChange?.('disconnected');
  };
}

function parseSseBlock(block: string): SseEventFrame | null {
  const lines = block.split(/\r?\n/);
  let event = 'message';
  let id: string | undefined;
  const dataLines: string[] = [];

  for (const line of lines) {
    if (!line || line.startsWith(':')) {
      continue;
    }
    const colon = line.indexOf(':');
    const field = colon >= 0 ? line.slice(0, colon) : line;
    const rawVal = colon >= 0 ? line.slice(colon + 1) : '';
    const value = rawVal.startsWith(' ') ? rawVal.slice(1) : rawVal;
    if (field === 'event') {
      event = value;
    } else if (field === 'id') {
      id = value;
    } else if (field === 'data') {
      dataLines.push(value);
    }
  }

  if (dataLines.length === 0) {
    return null;
  }
  return { id, event, data: dataLines.join('\n') };
}

function sleep(ms: number, signal: AbortSignal): Promise<void> {
  return new Promise((resolve) => {
    if (signal.aborted) {
      resolve();
      return;
    }
    const timer = setTimeout(resolve, ms);
    signal.addEventListener(
      'abort',
      () => {
        clearTimeout(timer);
        resolve();
      },
      { once: true },
    );
  });
}
