import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { CommandPalette } from '@/shared/components/CommandPalette';
import { BrandMark } from '@/shared/components/BrandMark';
import { Report } from '@/features/Investigation';
import { getMonochromeChartTheme } from '@/shared/utils/chartTheme';
import type { AnalysisResult } from '@/types/api';

describe('Monochrome Design System & Command Palette', () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('returns neutral black/white chart palettes for both dark and light schemes', () => {
    const dark = getMonochromeChartTheme('dark');
    const light = getMonochromeChartTheme('light');

    expect(dark.seriesPrimary).toBe('#FAFAFA');
    expect(dark.seriesSecondary).toBe('#A1A1AA');
    expect(dark.grid).toBe('#27272A');

    expect(light.seriesPrimary).toBe('#09090B');
    expect(light.seriesSecondary).toBe('#71717A');
    expect(light.grid).toBe('#E4E4E7');
  });

  it('renders monochrome BrandMark without blue decorative accents', () => {
    const { container } = render(<BrandMark subtitle="SRE Control Plane" />);
    expect(container.innerHTML).not.toMatch(/blue-|purple-|#4F8EF7/i);
    expect(screen.getByText('IncidentIQ')).toBeVisible();
  });

  it('filters commands, navigates on Enter, and triggers theme toggle in CommandPalette', () => {
    const onClose = vi.fn();
    const onSwitchProject = vi.fn();
    const onToggleTheme = vi.fn();

    render(
      <MemoryRouter initialEntries={['/projects/p1/overview']}>
        <Routes>
          <Route
            path="*"
            element={
              <CommandPalette
                open
                onClose={onClose}
                routes={[
                  { id: 'overview', label: 'Overview', group: 'Telemetry & Triage', to: '/projects/p1/overview' },
                  { id: 'logs', label: 'Log Explorer', group: 'Telemetry & Triage', to: '/projects/p1/logs' },
                ]}
                projects={[{ id: 'p1', name: 'Commerce Platform', slug: 'COMM' }]}
                activeProjectId="p1"
                onSwitchProject={onSwitchProject}
                resolvedScheme="dark"
                onToggleTheme={onToggleTheme}
              />
            }
          />
        </Routes>
      </MemoryRouter>,
    );

    const input = screen.getByLabelText('Command search');
    fireEvent.change(input, { target: { value: 'Theme' } });
    fireEvent.keyDown(input, { key: 'Enter' });

    expect(onToggleTheme).toHaveBeenCalledTimes(1);
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('renders structured monochrome AI investigation report sections', () => {
    const result: AnalysisResult = {
      analysisId: 'a-1',
      jobId: 'j-1',
      incidentId: 'inc-1',
      status: 'COMPLETED',
      analysisStatus: 'HYPOTHESES_AVAILABLE',
      provider: 'MOCK',
      model: 'deterministic-v1',
      promptVersion: 'v2',
      contextTruncated: false,
      summary: 'Database connection pool exhaustion triggered by spike.',
      observations: [{ description: '12 Hikari timeout errors in logs', evidenceIds: ['E1'] }],
      hypotheses: [
        {
          hypothesisId: 'H1',
          title: 'HikariCP Saturation',
          description: 'Pool max size reached',
          confidence: 'HIGH',
          evidenceIds: ['E1'],
          contradictingEvidenceIds: [],
          historicalKnowledgeIds: ['KB1'],
          verificationSteps: ['Inspect pg_stat_activity'],
          limitations: [],
        },
      ],
      recommendations: [{ action: 'Increase pool headroom', priority: 'P1', riskLevel: 'LOW', evidenceIds: ['E1'] }],
      missingEvidence: ['JDBC slow query trace'],
      limitations: [],
      relatedHistoricalIncidents: [],
      createdAt: '2026-12-15T10:00:00Z',
    };

    render(<Report result={result} />);
    expect(screen.getByText('CONFIDENCE: HIGH')).toBeVisible();
    expect(screen.getByText('Verified Supporting Observations')).toBeVisible();
    expect(screen.getByText('Recommended Next Steps & Verification')).toBeVisible();
    expect(screen.getByText('Likely Root Cause Hypotheses')).toBeVisible();
  });
});
