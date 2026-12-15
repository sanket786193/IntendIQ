import { afterEach, expect, it, vi } from 'vitest';
import { render, screen, fireEvent, waitFor, cleanup } from '@testing-library/react';
import { QueryClientProvider, QueryClient } from '@tanstack/react-query';
import { RuleEditor } from '@/features/Rules';
import { Citation } from '@/features/Investigation';
import { apiRequest, tokenStore } from '@/lib/apiClient';
import { serviceApi, logApi, knowledgeApi, notificationApi, incidentApi } from '@/lib/endpoints';
import { connectProjectSse } from '@/lib/sseClient';
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  vi.useRealTimers();
  tokenStore.set(null);
});
const tokens = { accessToken: 'access', refreshToken: 'refresh', expiresIn: 900, tokenType: 'Bearer' };
function respond() {
  const fetch = vi.fn(async (_path: string, _init?: RequestInit) => Response.json({ content: [] }));
  vi.stubGlobal('fetch', fetch);
  return fetch;
}
it('rotates expired authentication without replaying writes', async () => {
  tokenStore.set(tokens);
  const fetch = respond()
    .mockResolvedValueOnce(new Response(null, { status: 401 }))
    .mockResolvedValueOnce(Response.json({ ...tokens, accessToken: 'new' }));
  await expect(incidentApi.acknowledge('p', 'i', 3)).rejects.toMatchObject({ status: 401 });
  expect(fetch).toHaveBeenCalledTimes(2);
  expect(tokenStore.get()?.accessToken).toBe('new');
});
it('reports conflict details without retrying', async () => {
  const fetch = respond().mockResolvedValueOnce(Response.json({ detail: 'Newer version' }, { status: 409 }));
  await expect(apiRequest('/api/v1/projects')).rejects.toThrow('Newer version');
  expect(fetch).toHaveBeenCalledOnce();
});
it('uses POST for credential revocation and scopes inbox writes', async () => {
  const fetch = respond();
  await serviceApi.revokeCredential('p', 's', 'c');
  await notificationApi.markAllRead('p');
  expect(fetch.mock.calls[0][0]).toBe('/api/v1/projects/p/services/s/credentials/c/revoke');
  expect(fetch.mock.calls[0][1]?.method).toBe('POST');
  expect(fetch.mock.calls[1][0]).toContain('read-all?projectId=p');
});
it('encodes raw filter text and sends hybrid search in a JSON body', async () => {
  const fetch = respond();
  await logApi.search('p', { traceId: 'a&b', cursor: 'x+y' });
  await knowledgeApi.search('p', { strategy: 'HYBRID', query: 'service', topK: 5 });
  expect(fetch.mock.calls[0][0]).toContain('traceId=a%26b&cursor=x%2By');
  expect(JSON.parse(String(fetch.mock.calls[1][1]?.body)).strategy).toBe('HYBRID');
});
it('uses a latency-specific payload', async () => {
  const fetch = respond();
  render(
    <QueryClientProvider client={new QueryClient()}>
      <RuleEditor project="p" />
    </QueryClientProvider>,
  );
  fireEvent.click(screen.getByText('Create detection rule'));
  fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Latency' } });
  fireEvent.change(screen.getByLabelText('Signal'), { target: { value: 'LATENCY_THRESHOLD' } });
  expect(screen.queryByLabelText('Matching errors')).toBeNull();
  fireEvent.click(screen.getByText('Create rule'));
  await waitFor(() => expect(fetch.mock.calls.find(([, init]) => init?.method === 'POST')).toBeDefined());
  const body = JSON.parse(String(fetch.mock.calls.find(([, init]) => init?.method === 'POST')?.[1]?.body));
  expect(body.latencyThresholdMs).toBe(1000);
  expect(body.threshold).toBeUndefined();
});
it('opens cited evidence as inert text and handles unavailable references', () => {
  const { container } = render(
    <>
      <Citation
        id="e1"
        evidence={[{ evidenceId: 'e1', type: 'LOG', sourceId: 's', summary: '<img src=x>' }]}
      />
      <Citation id="e2" evidence={[]} />
    </>,
  );
  fireEvent.click(screen.getByText('e1'));
  expect(screen.getByText(/<img src=x>/)).toBeVisible();
  expect(container.querySelector('img')).toBeNull();
  fireEvent.click(screen.getByText('e2'));
  expect(screen.getByText(/Source unavailable/)).toBeVisible();
});
it('reconnects after transient SSE errors and stops on cleanup', async () => {
  vi.useFakeTimers();
  tokenStore.set(tokens);
  const fetch = vi.fn(async () => new Response(null, { status: 503 }));
  vi.stubGlobal('fetch', fetch);
  const close = connectProjectSse({ projectId: 'p', onEvent: vi.fn() });
  await vi.advanceTimersByTimeAsync(1001);
  expect(fetch).toHaveBeenCalledTimes(2);
  close();
  await vi.advanceTimersByTimeAsync(60000);
  expect(fetch).toHaveBeenCalledTimes(2);
});
it('surfaces RFC 9457 ProblemDetail validation errors map from backend', async () => {
  const fetch = respond().mockResolvedValueOnce(
    Response.json(
      {
        status: 400,
        title: 'Bad Request',
        detail: 'Request validation failed',
        errors: { password: 'Must contain uppercase', name: 'must not be blank' },
      },
      { status: 400 },
    ),
  );
  await expect(apiRequest('/api/v1/projects', { method: 'POST', body: '{}' })).rejects.toThrow(
    'Request validation failed (password: Must contain uppercase; name: must not be blank)',
  );
  expect(fetch).toHaveBeenCalledOnce();
});
