import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AppRoutes } from '@/App';
import { AuthProvider } from '@/context/AuthContext';
import { ProjectProvider } from '@/context/ProjectContext';
import { ThemeProvider } from '@/context/ThemeContext';
import { ToastProvider } from '@/app/providers/ToastContext';
import { tokenStore } from '@/lib/apiClient';
import { LandingPage } from '@/features/public/LandingPage';
import { DocsPortalPage } from '@/features/docs/DocsPortalPage';
import { DemoWorkspacePage } from '@/features/demo/DemoWorkspacePage';
import { Route, Routes } from 'react-router-dom';

function renderPublic(ui: React.ReactElement, initialEntries: string[] = ['/']) {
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

describe('IncidentIQ Phase F5 Release, Landing, Docs & Demo', () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
    tokenStore.set(null);
    sessionStorage.clear();
  });

  it('renders public landing page at / with real screenshots, architecture, and zero fake pricing', () => {
    renderPublic(<LandingPage />);

    expect(screen.getByRole('heading', { name: /Detect\. Investigate\. Resolve\./i })).toBeVisible();
    expect(screen.getAllByRole('link', { name: /Explore Live Demo/i }).length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByRole('link', { name: /View Architecture/i }).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByAltText(/Overview Dashboard screenshot/i)).toHaveAttribute('src', '/screenshots/overview.png');
    expect(screen.queryByText(/Pricing/i)).toBeNull();
  });

  it('routes / to public LandingPage rather than redirecting unauthenticated visitors', async () => {
    renderPublic(<AppRoutes />, ['/']);
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /Detect\. Investigate\. Resolve\./i })).toBeVisible();
    });
  });

  it('renders developer docs portal with multi-language SDK ingestion examples and env placeholders', () => {
    renderPublic(
      <Routes>
        <Route path="/docs/:topic" element={<DocsPortalPage />} />
      </Routes>,
      ['/docs/log-ingestion'],
    );

    expect(screen.getByRole('heading', { name: /Structured Log Ingestion & SDK Examples/i })).toBeVisible();
    expect(screen.getAllByText(/INCIDENTIQ_INGEST_KEY/).length).toBeGreaterThanOrEqual(1);

    fireEvent.click(screen.getByRole('tab', { name: 'Go' }));
    expect(screen.getByText(/http\.NewRequest\("POST"/)).toBeVisible();

    fireEvent.click(screen.getByRole('button', { name: /Batch \(\/logs\/ingest\/batch\)/i }));
    expect(screen.getAllByText(/\/api\/v1\/logs\/ingest\/batch/).length).toBeGreaterThanOrEqual(2);
  });

  it('executes isolated Commerce Platform demo simulation, deterministic AI RCA, evidence drawer & resolution', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => new Response('{}', { status: 404 })),
    );

    renderPublic(<DemoWorkspacePage />);

    expect(await screen.findByText(/Commerce Platform — Interactive IncidentIQ Demonstration/i)).toBeVisible();
    expect(screen.getByText(/Mode: Deterministic Browser Sandbox/i)).toBeVisible();
    expect(screen.getAllByText('Payment Service').length).toBeGreaterThanOrEqual(1);

    // Trigger Scenario A
    fireEvent.click(screen.getByRole('button', { name: /Scenario A: DB Connection Exhaustion/i }));
    await waitFor(() => {
      expect(screen.getByText(/1\. Synthetic Log Generator/i)).toBeVisible();
    });

    // Open Incidents & AI RCA tab and trigger deterministic RCA + resolve
    fireEvent.click(screen.getByRole('tab', { name: /Incidents & AI RCA/i }));
    fireEvent.click(screen.getByRole('button', { name: /Run Deterministic AI RCA/i }));
    expect(await screen.findByText(/Deterministic AI Investigation Report/i)).toBeVisible();

    fireEvent.click(screen.getByRole('button', { name: 'Cite [E1]' }));
    expect(await screen.findByRole('dialog')).toBeVisible();
    fireEvent.click(screen.getByRole('button', { name: 'Close evidence drawer' }));

    fireEvent.click(screen.getByRole('button', { name: /Resolve Incident/i }));
    await waitFor(() => {
      expect(screen.getAllByText('RESOLVED').length).toBeGreaterThanOrEqual(1);
    });

    // Search Knowledge Base tab
    fireEvent.click(screen.getByRole('tab', { name: /Knowledge Base/i }));
    fireEvent.change(screen.getByLabelText('Search demo runbooks'), { target: { value: 'HikariPool' } });
    expect(screen.getByText(/PostgreSQL HikariPool Connection Exhaustion Runbook/i)).toBeVisible();

    // Walkthrough Skip & Resume
    fireEvent.click(screen.getByRole('button', { name: /Skip Tour/i }));
    expect(screen.getByRole('button', { name: /Resume Walkthrough/i })).toBeVisible();
  });
});
