import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AppRoutes } from '@/App';
import { AuthProvider, useAuth } from '@/context/AuthContext';
import { ProjectProvider } from '@/context/ProjectContext';
import { ThemeProvider } from '@/context/ThemeContext';
import { ToastProvider } from '@/app/providers/ToastContext';
import { tokenStore } from '@/lib/apiClient';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { EvidenceDrawer } from '@/shared/components/EvidenceDrawer';
import { ChartContainer } from '@/shared/components/ChartContainer';
import { HypothesisCard, IncidentTools } from '@/features/Investigation';
import { ServiceDetailPage } from '@/pages/ServiceDetailPage';
import { ProjectSettingsPage } from '@/pages/ProjectSettingsPage';
import { LogExplorerPage } from '@/pages/LogExplorerPage';
import { Route, Routes } from 'react-router-dom';

function renderWithProviders(ui: React.ReactElement, initialEntries: string[] = ['/']) {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <ProjectProvider>
              <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
            </ProjectProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    </QueryClientProvider>,
  );
}

describe('IncidentIQ Enterprise UI & Security Workflows', () => {
  beforeEach(() => {
    tokenStore.set(null);
    localStorage.clear();
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('redirects unauthorized cross-project and VIEWER integration routes to 403 Forbidden', async () => {
    tokenStore.set({
      accessToken: 'jwt-viewer',
      refreshToken: 'ref-viewer',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/api/v1/users/me')) {
          return Response.json({
            id: 'u1',
            email: 'viewer@incidentiq.dev',
            firstName: 'View',
            lastName: 'User',
            roles: ['USER'],
            status: 'ACTIVE',
          });
        }
        if (url.includes('/api/v1/projects?')) {
          return Response.json({
            content: [
              {
                id: 'proj-allowed',
                name: 'Allowed Project',
                slug: 'allowed',
                status: 'ACTIVE',
                currentUserRole: 'VIEWER',
              },
            ],
          });
        }
        return Response.json({ content: [] });
      }),
    );

    const view1 = renderWithProviders(<AppRoutes />, ['/projects/proj-foreign/overview']);
    await waitFor(() => {
      expect(screen.getByText(/403 .* access denied/i)).toBeInTheDocument();
    });
    view1.unmount();

    renderWithProviders(<AppRoutes />, ['/projects/proj-allowed/integrations']);
    await waitFor(() => {
      expect(screen.getByText(/403 .* access denied/i)).toBeInTheDocument();
    });
  });

  it('executes destructive confirmation only after explicit ConfirmDialog interaction', () => {
    const onConfirm = vi.fn();
    const onCancel = vi.fn();
    render(
      <ConfirmDialog
        open={true}
        title="Revoke Service API Key?"
        description="Log ingestion using this key will stop."
        confirmLabel="Revoke Key"
        onConfirm={onConfirm}
        onCancel={onCancel}
      />,
    );

    expect(screen.getByText('Revoke Service API Key?')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(onCancel).toHaveBeenCalledOnce();
    expect(onConfirm).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Revoke Key' }));
    expect(onConfirm).toHaveBeenCalledOnce();
  });

  it('opens HypothesisCard evidence chips in EvidenceDrawer safely as inert text', () => {
    const onSelectEvidence = vi.fn();
    const { container } = render(
      <>
        <HypothesisCard
          hypothesis={{
            hypothesisId: 'H1',
            title: 'HikariCP Pool Exhaustion',
            description: 'Connections exhausted under surge.',
            confidence: 'HIGH',
            evidenceIds: ['E1'],
            contradictingEvidenceIds: [],
            historicalKnowledgeIds: ['DOC-7'],
            verificationSteps: ['Check pg_stat_activity'],
            limitations: [],
          }}
          evidence={[
            {
              evidenceId: 'E1',
              type: 'LOG_EVENT',
              sourceId: 'log-uuid-99',
              summary: 'Connection is not available <script>alert(1)</script>',
            },
          ]}
          onSelectEvidence={onSelectEvidence}
        />
        <EvidenceDrawer
          evidenceId="E1"
          evidence={[
            {
              evidenceId: 'E1',
              type: 'LOG_EVENT',
              sourceId: 'log-uuid-99',
              summary: 'Connection is not available <script>alert(1)</script>',
            },
          ]}
          onClose={vi.fn()}
        />
      </>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'E1' }));
    expect(onSelectEvidence).toHaveBeenCalledWith('E1');
    expect(screen.getByText(/log-uuid-99/)).toBeInTheDocument();
    expect(screen.getByText(/<script>alert\(1\)<\/script>/)).toBeInTheDocument();
    expect(container.querySelector('script')).toBeNull();
  });

  it('toggles ChartContainer accessible data table mode via aria-expanded', () => {
    render(
      <ChartContainer
        title="Log Volume"
        unit="events"
        tableColumns={['Bucket', 'Errors']}
        tableRows={[['12:00', 42]]}
      >
        <div>Chart Canvas</div>
      </ChartContainer>,
    );

    const toggle = screen.getByRole('button', { name: /data table/i });
    expect(toggle).toHaveAttribute('aria-expanded', 'false');
    fireEvent.click(toggle);
    expect(toggle).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('table')).toBeInTheDocument();
    expect(screen.getByText('42')).toBeInTheDocument();
  });

  it(
    'redirects authenticated legacy /dashboard shortcut to canonical /projects/:id/overview',
    async () => {
    tokenStore.set({
      accessToken: 'jwt-owner',
      refreshToken: 'ref-owner',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/api/v1/users/me')) {
          return Response.json({
            id: 'u1',
            email: 'owner@incidentiq.dev',
            firstName: 'Pat',
            lastName: 'Owner',
            roles: ['USER'],
            status: 'ACTIVE',
          });
        }
        if (url.includes('/api/v1/projects?')) {
          return Response.json({
            content: [
              {
                id: 'proj-1',
                name: 'Alpha Prod',
                slug: 'alpha-prod',
                status: 'ACTIVE',
                currentUserRole: 'OWNER',
              },
            ],
          });
        }
        if (url.includes('/dashboard/overview')) {
          return Response.json({
            projectId: 'proj-1',
            range: '24H',
            activeIncidents: 2,
            criticalIncidents: 1,
            highIncidents: 1,
            resolvedInPeriod: 4,
            activeServices: 3,
            totalLogsInPeriod: 1200,
            errorLogsInPeriod: 12,
            errorRatePercent: 1.0,
            aiAnalysesCompleted: 2,
            knowledgeDocumentsIndexed: 5,
            recentUnreadNotifications: 1,
          });
        }
        if (url.includes('/notifications/unread-count')) {
          return Response.json({ unreadCount: 1 });
        }
        if (url.includes('/dashboard/incident-trends') || url.includes('/dashboard/log-volume')) {
          return Response.json({ series: [] });
        }
        if (url.includes('/dashboard/service-summary')) {
          return Response.json([]);
        }
        return Response.json({ content: [] });
      }),
    );

    renderWithProviders(<AppRoutes />, ['/dashboard']);
    await waitFor(
      () => {
        expect(screen.getByRole('heading', { name: /Operational Command Overview/i })).toBeInTheDocument();
        expect(screen.getAllByText(/Alpha Prod/i).length).toBeGreaterThanOrEqual(1);
      },
      { timeout: 10000 },
    );
  }, 15000);

  it('clears project selection and onboarding progress from browser storage on logout (DEF-FE-001)', async () => {
    tokenStore.set({
      accessToken: 'jwt-1',
      refreshToken: 'ref-1',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    localStorage.setItem('iiq_active_project', 'proj-secret');
    sessionStorage.setItem('setup-u-clean', JSON.stringify({ project: 'proj-secret' }));

    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.includes('/api/v1/users/me')) {
          return Response.json({ id: 'u-clean', email: 'clean@incidentiq.dev', firstName: 'A', lastName: 'B' });
        }
        if (url.includes('/api/v1/projects?')) {
          return Response.json({
            content: [{ id: 'proj-secret', name: 'Secret Proj', slug: 'sec', status: 'ACTIVE', currentUserRole: 'OWNER' }],
          });
        }
        return Response.json({});
      }),
    );

    function LogoutButton() {
      const { isAuthenticated, logout } = useAuth();
      return isAuthenticated ? (
        <button type="button" onClick={() => void logout()}>
          Do Logout
        </button>
      ) : (
        <span>Signed Out</span>
      );
    }

    renderWithProviders(<LogoutButton />);
    const btn = await screen.findByRole('button', { name: 'Do Logout' });
    fireEvent.click(btn);
    await waitFor(() => expect(screen.getByText('Signed Out')).toBeInTheDocument());
    expect(localStorage.getItem('iiq_active_project')).toBeNull();
    expect(sessionStorage.getItem('setup-u-clean')).toBeNull();
    expect(tokenStore.get()).toBeNull();
  });

  it('allows clearing optional fields when updating ServiceDetailPage settings (DEF-FE-003)', async () => {
    tokenStore.set({
      accessToken: 'jwt-1',
      refreshToken: 'ref-1',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    localStorage.setItem('iiq_active_project', 'proj-1');
    const patchPayloads: Array<Record<string, unknown>> = [];

    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url.includes('/api/v1/users/me')) {
          return Response.json({ id: 'u1', email: 'a@b.com', firstName: 'A', lastName: 'B' });
        }
        if (url.includes('/api/v1/projects?')) {
          return Response.json({
            content: [{ id: 'proj-1', name: 'Alpha', slug: 'alpha', status: 'ACTIVE', currentUserRole: 'OWNER' }],
          });
        }
        if (url.endsWith('/services/svc-1') && init?.method === 'PATCH') {
          patchPayloads.push(JSON.parse(String(init.body)) as Record<string, unknown>);
          return Response.json({
            id: 'svc-1',
            projectId: 'proj-1',
            name: 'billing-api',
            slug: 'billing-api',
            environment: 'PRODUCTION',
            description: '',
            status: 'ACTIVE',
          });
        }
        if (url.endsWith('/services/svc-1')) {
          return Response.json({
            id: 'svc-1',
            projectId: 'proj-1',
            name: 'billing-api',
            slug: 'billing-api',
            environment: 'PRODUCTION',
            description: 'Old description',
            technologyStack: 'Java 21',
            status: 'ACTIVE',
            createdAt: '2026-12-01T00:00:00Z',
            updatedAt: '2026-12-01T00:00:00Z',
          });
        }
        return Response.json({ content: [] });
      }),
    );

    renderWithProviders(
      <Routes>
        <Route path="/projects/:projectId/services/:serviceId" element={<ServiceDetailPage />} />
      </Routes>,
      ['/projects/proj-1/services/svc-1'],
    );

    const settingsTab = await screen.findByRole('tab', { name: 'Settings' });
    fireEvent.click(settingsTab);

    const descInput = screen.getByLabelText('Description') as HTMLInputElement;
    expect(descInput.value).toBe('Old description');
    fireEvent.change(descInput, { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save changes' }));

    await waitFor(() => expect(patchPayloads).toHaveLength(1));
    expect(patchPayloads[0].description).toBe('');
  });

  it('links related incidents cleanly via IncidentTools (DEF-FE-007)', async () => {
    const linkPayloads: Array<Record<string, unknown>> = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url.endsWith('/relationships') && init?.method === 'POST') {
          linkPayloads.push(JSON.parse(String(init.body)) as Record<string, unknown>);
          return Response.json({ sourceIncidentId: 'inc-1', targetIncidentId: 'inc-2', relationshipType: 'RELATED_TO' });
        }
        return Response.json([]);
      }),
    );

    renderWithProviders(
      <IncidentTools
        canAct={true}
        manage={true}
        i={{
          id: 'inc-1',
          reference: 'INC-1',
          projectId: 'proj-1',
          serviceId: 'svc-1',
          serviceName: 'checkout',
          environment: 'PRODUCTION',
          title: 'Timeout',
          source: 'MANUAL',
          status: 'OPEN',
          severity: 'HIGH',
          originalSeverity: 'HIGH',
          evidenceCount: 0,
          createdAt: '2026-12-01T00:00:00Z',
          lastActivityAt: '2026-12-01T00:00:00Z',
          reopenCount: 0,
          version: 1,
        }}
      />,
    );

    fireEvent.change(screen.getByLabelText('Link target incident UUID'), { target: { value: 'inc-2' } });
    fireEvent.change(screen.getByLabelText('Relationship reason'), { target: { value: 'Shared DB pool' } });
    fireEvent.click(screen.getByRole('button', { name: 'Link' }));

    await waitFor(() => expect(linkPayloads).toHaveLength(1));
    expect(linkPayloads[0]).toMatchObject({ targetIncidentId: 'inc-2', relationshipType: 'RELATED_TO', reason: 'Shared DB pool' });
  });

  it('syncs ProjectSettingsPage initialTab and persists AI/RAG settings (DEF-FE-006)', async () => {
    tokenStore.set({
      accessToken: 'jwt-1',
      refreshToken: 'ref-1',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    localStorage.setItem('iiq_active_project', 'proj-1');
    const aiUpdates: Array<Record<string, unknown>> = [];

    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url.includes('/api/v1/users/me')) {
          return Response.json({ id: 'u1', email: 'a@b.com', firstName: 'A', lastName: 'B' });
        }
        if (url.includes('/api/v1/projects?')) {
          return Response.json({
            content: [{ id: 'proj-1', name: 'Alpha', slug: 'alpha', status: 'ACTIVE', currentUserRole: 'OWNER' }],
          });
        }
        if (url.includes('/ai/settings') && init?.method === 'PUT') {
          aiUpdates.push(JSON.parse(String(init.body)) as Record<string, unknown>);
          return Response.json({
            projectId: 'proj-1',
            aiEnabled: true,
            autoAnalysisEnabled: true,
            eligibleSeverities: ['CRITICAL', 'HIGH'],
            preferredProvider: 'OLLAMA',
            preferredModel: 'llama3.2',
            monthlyTokenBudget: 500000,
            maxJobsPerDay: 50,
          });
        }
        if (url.includes('/ai/settings')) {
          return Response.json({
            projectId: 'proj-1',
            aiEnabled: true,
            autoAnalysisEnabled: true,
            eligibleSeverities: ['CRITICAL', 'HIGH'],
            preferredProvider: 'OPENAI',
            preferredModel: 'gpt-4o-mini',
            monthlyTokenBudget: 500000,
            maxJobsPerDay: 50,
          });
        }
        if (url.includes('/knowledge/settings')) {
          return Response.json({
            projectId: 'proj-1',
            ragEnabled: true,
            autoIndexIncidents: true,
            defaultStrategy: 'HYBRID',
            topK: 5,
          });
        }
        return Response.json([]);
      }),
    );

    renderWithProviders(<ProjectSettingsPage initialTab="ai-rag" />);
    const providerSelect = await screen.findByLabelText('Preferred AI provider');
    fireEvent.change(providerSelect, { target: { value: 'OLLAMA' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save AI Governance' }));

    await waitFor(() => expect(aiUpdates).toHaveLength(1));
    expect(aiUpdates[0].preferredProvider).toBe('OLLAMA');
  });

  it('preserves correlationId and keyword query params in LogExplorerPage (DEF-INT-005)', async () => {
    tokenStore.set({
      accessToken: 'jwt-1',
      refreshToken: 'ref-1',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    localStorage.setItem('iiq_active_project', 'proj-1');
    const requestedUrls: string[] = [];

    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        requestedUrls.push(url);
        if (url.includes('/api/v1/users/me')) {
          return Response.json({ id: 'u1', email: 'a@b.com', firstName: 'A', lastName: 'B' });
        }
        if (url.includes('/api/v1/projects?')) {
          return Response.json({
            content: [{ id: 'proj-1', name: 'Alpha', slug: 'alpha', status: 'ACTIVE', currentUserRole: 'OWNER' }],
          });
        }
        if (url.includes('/services')) {
          return Response.json({ content: [] });
        }
        if (url.includes('/logs')) {
          return Response.json({ items: [], hasMore: false });
        }
        return Response.json([]);
      }),
    );

    renderWithProviders(
      <Routes>
        <Route path="/projects/:projectId/logs" element={<LogExplorerPage />} />
      </Routes>,
      ['/projects/proj-1/logs?correlationId=corr-42&keyword=HikariPool'],
    );

    await waitFor(() =>
      expect(
        requestedUrls.some(
          (u) => u.includes('/api/v1/projects/proj-1/logs') && u.includes('correlationId=corr-42') && u.includes('messageKeyword=HikariPool'),
        ),
      ).toBe(true),
    );
    expect((screen.getByLabelText('Correlation ID') as HTMLInputElement).value).toBe('corr-42');
    expect((screen.getByLabelText('Search log message keyword') as HTMLInputElement).value).toBe('HikariPool');
  });
});
