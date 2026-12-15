import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CheckCircle2, KeyRound, Rocket, ShieldCheck } from 'lucide-react';
import { clsx } from 'clsx';
import { useAuth } from '@/context/AuthContext';
import { useProject } from '@/context/ProjectContext';
import { detectionApi, projectApi, serviceApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card } from '@/components/ui/Badges';
import { CopyButton } from '@/shared/components/CodeBlock';
import { Connect } from '@/features/Connect';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';

const STEPS = [
  'Account',
  'Create project',
  'Register service',
  'Generate API key',
  'Integrate SDK',
  'Verify test log',
  'Detection rules',
  'Dashboard',
];

export function OnboardingPage() {
  const { setActiveProjectId, refetchProjects } = useProject();
  const navigate = useNavigate();
  const { user } = useAuth();
  const storageKey = `setup-${user?.id ?? 'anon'}`;

  const [progress, setProgress] = useState<{ project?: string; service?: string }>(() => {
    try {
      return JSON.parse(sessionStorage.getItem(storageKey) || '{}') as { project?: string; service?: string };
    } catch {
      return {};
    }
  });

  function saveProgress(next: { project?: string; service?: string }) {
    setProgress(next);
    try {
      sessionStorage.setItem(storageKey, JSON.stringify(next));
    } catch {
      // Ignore storage restricted frames
    }
  }

  const [rulesReady, setRulesReady] = useState(false);
  const [logVerified, setLogVerified] = useState(false);
  const [projectName, setProjectName] = useState('');
  const [projectDesc, setProjectDesc] = useState('');
  const [serviceName, setServiceName] = useState('');
  const [env, setEnv] = useState<'PRODUCTION' | 'STAGING' | 'DEVELOPMENT'>('PRODUCTION');
  const [issuedApiKey, setIssuedApiKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [running, setRunning] = useState(false);

  const activeStep = issuedApiKey
    ? rulesReady
      ? 7
      : logVerified
        ? 6
        : 4
    : progress.service
      ? 3
      : progress.project
        ? 2
        : 1;

  const handleBootstrap = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setRunning(true);
    try {
      const proj = progress.project
        ? { id: progress.project }
        : await projectApi.create({ name: projectName.trim(), description: projectDesc.trim() || undefined });
      saveProgress({ project: proj.id });
      await refetchProjects();
      setActiveProjectId(proj.id);

      const svc = progress.service
        ? { id: progress.service }
        : await serviceApi.register(proj.id, {
            name: serviceName.trim(),
            description: 'Primary monitored service',
            environment: env,
          });
      saveProgress({ project: proj.id, service: svc.id });

      const cred = await serviceApi.createCredential(proj.id, svc.id, {
        name: `${serviceName.trim() || 'primary'}-shipper`,
        expiresInDays: 90,
      });
      try {
        sessionStorage.removeItem(storageKey);
      } catch {
        // ignore
      }
      await refetchProjects();
      setActiveProjectId(proj.id);
      setIssuedApiKey(cred.apiKey ?? null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Workspace bootstrap failed');
    } finally {
      setRunning(false);
    }
  };

  return (
    <div className="min-h-screen bg-canvas flex items-center justify-center p-4 sm:p-8">
      <div className="w-full max-w-2xl space-y-4">
        <Card className="p-6 space-y-5">
          <div className="flex items-start justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="rounded-lg bg-elevated border border-border p-2 text-fg">
                <Rocket className="h-5 w-5" aria-hidden="true" />
              </div>
              <div>
                <h1 className="text-lg font-bold">Set up IncidentIQ Monitoring</h1>
                <p className="text-xs text-muted">
                  Guided workspace provisioning &bull; Step {activeStep + 1} of {STEPS.length}: {STEPS[activeStep]}
                </p>
              </div>
            </div>
            <Link to="/projects" className="secondary">
              Return to projects
            </Link>
          </div>

          <ol className="grid grid-cols-4 sm:grid-cols-8 gap-1.5 text-[10px]" aria-label="Onboarding progress">
            {STEPS.map((label, idx) => {
              const complete = idx < activeStep;
              const current = idx === activeStep;
              return (
                <li
                  key={label}
                  className={clsx(
                    'rounded border px-2 py-1.5 text-center truncate',
                    complete
                      ? 'border-emerald-500/40 bg-emerald-500/10 text-emerald-300'
                      : current
                        ? 'border-border-strong bg-accent text-fg font-semibold'
                        : 'border-border bg-canvas text-muted',
                  )}
                  title={label}
                >
                  {idx + 1}. {label}
                </li>
              );
            })}
          </ol>

          {error && (
            <div role="alert" className="rounded border border-red-500/40 bg-red-500/10 p-3 text-xs text-red-300">
              {error}
            </div>
          )}

          {!issuedApiKey ? (
            <form onSubmit={handleBootstrap} className="space-y-4">
              {!progress.project && (
                <div className="space-y-3">
                  <div>
                    <label htmlFor="ob-proj-name" className="block text-xs font-medium text-muted mb-1">
                      Project Name
                    </label>
                    <input
                      id="ob-proj-name"
                      required
                      value={projectName}
                      onChange={(e) => setProjectName(e.target.value)}
                      placeholder="e.g., Production Core Platform"
                      className="field"
                    />
                  </div>
                  <div>
                    <label htmlFor="ob-proj-desc" className="block text-xs font-medium text-muted mb-1">
                      Description (optional)
                    </label>
                    <input
                      id="ob-proj-desc"
                      value={projectDesc}
                      onChange={(e) => setProjectDesc(e.target.value)}
                      placeholder="Customer-facing checkout and billing microservices"
                      className="field"
                    />
                  </div>
                </div>
              )}

              {!progress.service && (
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label htmlFor="ob-svc-name" className="block text-xs font-medium text-muted mb-1">
                      First Monitored Service
                    </label>
                    <input
                      id="ob-svc-name"
                      required
                      value={serviceName}
                      onChange={(e) => setServiceName(e.target.value)}
                      placeholder="e.g., payments-api"
                      className="field"
                    />
                  </div>
                  <div>
                    <label htmlFor="ob-svc-env" className="block text-xs font-medium text-muted mb-1">
                      Environment
                    </label>
                    <select
                      id="ob-svc-env"
                      value={env}
                      onChange={(e) => setEnv(e.target.value as 'PRODUCTION' | 'STAGING' | 'DEVELOPMENT')}
                      className="field"
                    >
                      <option value="PRODUCTION">PRODUCTION</option>
                      <option value="STAGING">STAGING</option>
                      <option value="DEVELOPMENT">DEVELOPMENT</option>
                    </select>
                  </div>
                </div>
              )}

              <button type="submit" disabled={running} className="primary w-full py-2.5 text-sm">
                {running ? 'Provisioning workspace...' : 'Create Project, Service & API Key'}
              </button>
            </form>
          ) : (
            <div className="space-y-5">
              <div className="rounded-lg border border-emerald-500/35 bg-emerald-500/10 p-4 space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-emerald-300 font-semibold text-sm">
                    <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
                    <span>Service Credential Issued</span>
                  </div>
                  <CopyButton text={issuedApiKey} label="Copy key" />
                </div>
                <p className="text-xs text-muted flex items-center gap-1.5">
                  <KeyRound className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                  <span>Copy this key now. For security, the plaintext key is never stored or displayed again.</span>
                </p>
                <code className="block break-all rounded bg-canvas p-3 font-mono text-xs text-emerald-300 border border-border">
                  {issuedApiKey}
                </code>
              </div>

              <Connect
                secret={issuedApiKey}
                project={progress.project!}
                service={progress.service!}
                onVerified={() => setLogVerified(true)}
              />

              <div className="flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-border">
                <button
                  type="button"
                  className="secondary"
                  disabled={rulesReady || running}
                  onClick={async () => {
                    setRunning(true);
                    setError(null);
                    try {
                      await detectionApi.initDefaults(progress.project!);
                      setRulesReady(true);
                    } catch (e) {
                      setError((e as Error).message);
                    } finally {
                      setRunning(false);
                    }
                  }}
                >
                  <ShieldCheck className="h-4 w-4 text-fg" aria-hidden="true" />
                  <span>{rulesReady ? 'Default rules initialized' : 'Configure default detection rules'}</span>
                </button>

                <button
                  type="button"
                  onClick={() => navigate(buildProjectPath(progress.project!, 'overview'))}
                  className="primary px-5 py-2 text-xs"
                >
                  Enter Command Center
                </button>
              </div>
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
