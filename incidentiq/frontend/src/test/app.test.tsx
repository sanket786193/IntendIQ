import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { apiRequest, refreshAccessTokenSingleFlight, tokenStore } from '@/lib/apiClient';
import { connectProjectSse } from '@/lib/sseClient';
import { LoginPage } from '@/pages/AuthPages';
import { AuthProvider } from '@/context/AuthContext';
import { ThemeProvider } from '@/context/ThemeContext';
import { SeverityBadge, StatusBadge, formatDurationSeconds } from '@/components/ui/Badges';

describe('IncidentIQ Frontend Core', () => {
  beforeEach(() => {
    tokenStore.set(null);
    vi.restoreAllMocks();
  });

  it('renders severity and status badges and formats durations cleanly', () => {
    render(
      <div>
        <SeverityBadge severity="CRITICAL" />
        <StatusBadge status="INVESTIGATING" />
        <span>{formatDurationSeconds(150)}</span>
      </div>
    );
    expect(screen.getByText('CRITICAL')).toBeInTheDocument();
    expect(screen.getByText('INVESTIGATING')).toBeInTheDocument();
    expect(screen.getByText('3m')).toBeInTheDocument();
  });

  it('coalesces concurrent 401 refresh calls via single-flight lock', async () => {
    tokenStore.set({ accessToken: 'old-jwt', refreshToken: 'ref-1', tokenType: 'Bearer', expiresIn: 900 });

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.includes('/api/v1/auth/refresh')) {
        return new Response(
          JSON.stringify({ accessToken: 'new-jwt', refreshToken: 'ref-2', tokenType: 'Bearer', expiresIn: 900 }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }
      const auth = new Headers(init?.headers).get('Authorization');
      if (auth === 'Bearer old-jwt') {
        return new Response(JSON.stringify({ detail: 'expired' }), { status: 401 });
      }
      return new Response(JSON.stringify({ ok: true }), { status: 200 });
    });
    vi.stubGlobal('fetch', fetchMock);

    const [a, b] = await Promise.all([
      apiRequest<{ ok: boolean }>('/api/v1/projects'),
      apiRequest<{ ok: boolean }>('/api/v1/notifications/unread-count'),
    ]);

    expect(a.ok).toBe(true);
    expect(b.ok).toBe(true);
    const refreshCalls = fetchMock.mock.calls.filter(([u]) => String(u).includes('/api/v1/auth/refresh'));
    expect(refreshCalls).toHaveLength(1);
    expect(tokenStore.get()?.accessToken).toBe('new-jwt');
  });

  it('sends Authorization Bearer header (not URL token) on SSE connection and parses frames', async () => {
    tokenStore.set({ accessToken: 'sse-jwt-token', refreshToken: 'ref-1', tokenType: 'Bearer', expiresIn: 900 });
    const received: Array<{ event: string; data: string }> = [];

    const stream = new ReadableStream({
      start(controller) {
        const encoder = new TextEncoder();
        controller.enqueue(encoder.encode('event: INCIDENT_CREATED\nid: evt-1\ndata: {"title":"DB Down"}\n\n'));
        controller.close();
      },
    });

    const fetchMock = vi.fn(async () => new Response(stream, { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    const stop = connectProjectSse({
      projectId: 'proj-123',
      onEvent: (frame) => received.push({ event: frame.event, data: frame.data }),
    });

    await waitFor(() => expect(received.length).toBeGreaterThanOrEqual(1));
    stop();

    const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toBe('/api/v1/projects/proj-123/events/stream');
    expect(url).not.toContain('sse-jwt-token');
    expect((init.headers as Record<string, string>).Authorization).toBe('Bearer sse-jwt-token');
    expect(received[0].event).toBe('INCIDENT_CREATED');
  });

  it('validates login form fields cleanly and prevents invalid submission', async () => {
    const qc = new QueryClient();
    render(
      <QueryClientProvider client={qc}>
        <ThemeProvider>
          <AuthProvider>
            <MemoryRouter>
              <LoginPage />
            </MemoryRouter>
          </AuthProvider>
        </ThemeProvider>
      </QueryClientProvider>
    );

    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));
    await waitFor(() => {
      expect(screen.getByText(/enter a valid email address/i)).toBeInTheDocument();
    });
  });

  it('clears tokens gracefully when refresh fails', async () => {
    tokenStore.set({ accessToken: 'bad', refreshToken: 'bad-ref', tokenType: 'Bearer', expiresIn: 900 });
    vi.stubGlobal('fetch', vi.fn(async () => new Response('{}', { status: 401 })));
    const next = await refreshAccessTokenSingleFlight();
    expect(next).toBeNull();
    expect(tokenStore.get()).toBeNull();
  });
});
