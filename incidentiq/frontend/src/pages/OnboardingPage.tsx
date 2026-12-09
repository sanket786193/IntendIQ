import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCircle2, KeyRound, Rocket, ShieldCheck } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { detectionApi, projectApi, serviceApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card } from '@/components/ui/Badges';

export function OnboardingPage() {
  const { setActiveProjectId, refetchProjects } = useProject();
  const navigate = useNavigate();

  const [projectName, setProjectName] = useState('Production Checkout');
  const [projectDesc, setProjectDesc] = useState('Core checkout and payment telemetry workspace');
  const [serviceName, setServiceName] = useState('payment-service');
  const [env, setEnv] = useState<'PRODUCTION' | 'STAGING' | 'DEVELOPMENT'>('PRODUCTION');
  const [issuedApiKey, setIssuedApiKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [running, setRunning] = useState(false);

  const handleBootstrap = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setRunning(true);
    try {
      const proj = await projectApi.create({ name: projectName, description: projectDesc });
      const svc = await serviceApi.register(proj.id, {
        name: serviceName,
        description: 'Primary monitored service',
        environment: env,
        technologyStack: 'Java 21 / Spring Boot',
        serviceVersion: '1.0.0',
      });
      const cred = await serviceApi.createCredential(proj.id, svc.id, {
        name: `${serviceName}-shipper`,
        expiresInDays: 90,
      });
      await detectionApi.initDefaults(proj.id);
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
    <div className="min-h-screen bg-canvas flex items-center justify-center p-4">
      <div className="w-full max-w-xl">
        <Card className="p-6">
          <div className="flex items-center gap-3 mb-4">
            <Rocket className="h-6 w-6 text-blue-400" aria-hidden="true" />
            <div>
              <h1 className="text-lg font-bold">Bootstrap Your First IncidentIQ Project</h1>
              <p className="text-xs text-muted">
                Creates your project, registers a monitored service, generates a log ingestion key, and enables default SRE detection rules.
              </p>
            </div>
          </div>

          {error && (
            <div role="alert" className="mb-4 rounded border border-red-500/40 bg-red-500/10 p-3 text-xs text-red-300">
              {error}
            </div>
          )}

          {!issuedApiKey ? (
            <form onSubmit={handleBootstrap} className="space-y-4">
              <div>
                <label htmlFor="ob-proj-name" className="block text-xs font-medium text-muted mb-1">
                  Project Name
                </label>
                <input
                  id="ob-proj-name"
                  required
                  value={projectName}
                  onChange={(e) => setProjectName(e.target.value)}
                  className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
                />
              </div>

              <div>
                <label htmlFor="ob-proj-desc" className="block text-xs font-medium text-muted mb-1">
                  Description
                </label>
                <input
                  id="ob-proj-desc"
                  value={projectDesc}
                  onChange={(e) => setProjectDesc(e.target.value)}
                  className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
                />
              </div>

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
                    className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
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
                    className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
                  >
                    <option value="PRODUCTION">PRODUCTION</option>
                    <option value="STAGING">STAGING</option>
                    <option value="DEVELOPMENT">DEVELOPMENT</option>
                  </select>
                </div>
              </div>

              <button
                type="submit"
                disabled={running}
                className="w-full rounded-md bg-blue-600 hover:bg-blue-500 disabled:opacity-60 py-2.5 text-sm font-semibold text-white"
              >
                {running ? 'Provisioning workspace...' : 'Create Project, Service & API Key'}
              </button>
            </form>
          ) : (
            <div className="space-y-4">
              <div className="rounded-lg border border-emerald-500/35 bg-emerald-500/10 p-4">
                <div className="flex items-center gap-2 text-emerald-300 font-semibold text-sm mb-2">
                  <CheckCircle2 className="h-4 w-4" />
                  <span>Workspace Provisioned</span>
                </div>
                <p className="text-xs text-muted mb-2 flex items-center gap-1.5">
                  <KeyRound className="h-3.5 w-3.5" />
                  Copy this log ingestion API key now. For security, it will never be shown again:
                </p>
                <code className="block break-all rounded bg-canvas p-3 font-mono text-xs text-emerald-300 border border-border">
                  {issuedApiKey}
                </code>
              </div>

              <div className="flex items-center gap-2 text-xs text-muted">
                <ShieldCheck className="h-4 w-4 text-blue-400" />
                <span>Default detection rules (DB timeout, HTTP 5xx rate, latency spike, FATAL crash) initialized.</span>
              </div>

              <button
                type="button"
                onClick={() => navigate('/dashboard')}
                className="w-full rounded-md bg-blue-600 hover:bg-blue-500 py-2 text-sm font-semibold text-white"
              >
                Enter Command Center
              </button>
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
