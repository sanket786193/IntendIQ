import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Monitor, Moon, Sun, UserPlus } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { useTheme, type ColorSchemePreference } from '@/context/ThemeContext';
import { analysisApi, knowledgeApi, projectApi } from '@/lib/endpoints';
import { Card } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel } from '@/components/ui/DataState';
import { ApiError } from '@/lib/apiClient';

export function ProjectSettingsPage() {
  const { activeProjectId, activeProject } = useProject();
  const { scheme, resolvedScheme, setScheme } = useTheme();
  const queryClient = useQueryClient();
  const isOwner = activeProject?.currentUserRole === 'OWNER';
  const canConfig = isOwner || activeProject?.currentUserRole === 'MAINTAINER';

  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<'MAINTAINER' | 'RESPONDER' | 'VIEWER'>('RESPONDER');
  const [error, setError] = useState<string | null>(null);

  const membersQuery = useQuery({
    queryKey: ['project', activeProjectId, 'members'],
    queryFn: () => projectApi.listMembers(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const aiQuery = useQuery({
    queryKey: ['project', activeProjectId, 'ai-settings'],
    queryFn: () => analysisApi.getSettings(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const ragQuery = useQuery({
    queryKey: ['project', activeProjectId, 'rag-settings'],
    queryFn: () => knowledgeApi.getSettings(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const inviteMut = useMutation({
    mutationFn: () => projectApi.addMember(activeProjectId!, { email: inviteEmail, role: inviteRole }),
    onSuccess: () => {
      setInviteEmail('');
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['project', activeProjectId, 'members'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to add member'),
  });

  const toggleAiMut = useMutation({
    mutationFn: (aiEnabled: boolean) => analysisApi.updateSettings(activeProjectId!, { aiEnabled }),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['project', activeProjectId, 'ai-settings'] }),
  });

  const toggleRagMut = useMutation({
    mutationFn: (ragEnabled: boolean) => knowledgeApi.updateSettings(activeProjectId!, { ragEnabled }),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['project', activeProjectId, 'rag-settings'] }),
  });

  if (!activeProjectId) return <EmptyPanel title="No project selected" description="Select a project first." />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-bold tracking-tight">Project, Team & Workspace Settings</h1>
        <p className="text-xs text-muted">RBAC members, AI & RAG toggles, and console color-scheme preferences</p>
      </div>

      {error && <ErrorPanel message={error} />}

      {/* Appearance */}
      <Card>
        <h2 className="text-sm font-semibold mb-3">Interface Appearance</h2>
        <div className="flex flex-wrap gap-2 text-xs">
          {(
            [
              { id: 'system', label: `System (${resolvedScheme})`, icon: Monitor },
              { id: 'dark', label: 'Dark (SRE Command)', icon: Moon },
              { id: 'light', label: 'Light', icon: Sun },
            ] as Array<{ id: ColorSchemePreference; label: string; icon: typeof Sun }>
          ).map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              type="button"
              onClick={() => setScheme(id)}
              className={`inline-flex items-center gap-2 rounded-md border px-3 py-2 font-medium ${
                scheme === id ? 'border-blue-500 bg-blue-500/15 text-blue-400' : 'border-border bg-canvas text-muted'
              }`}
            >
              <Icon className="h-4 w-4" aria-hidden="true" />
              {label}
            </button>
          ))}
        </div>
      </Card>

      {/* AI & RAG Governance */}
      {canConfig && (
        <Card className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
          <div className="rounded border border-border bg-canvas p-3 flex items-center justify-between">
            <div>
              <p className="font-semibold text-sm">AI Root Cause Analysis</p>
              <p className="text-muted mt-0.5">
                Provider: {aiQuery.data?.preferredProvider ?? 'DEFAULT'} &bull; Monthly budget: {aiQuery.data?.monthlyTokenBudget?.toLocaleString() ?? '—'} tokens
              </p>
            </div>
            {aiQuery.data && (
              <button
                type="button"
                onClick={() => toggleAiMut.mutate(!aiQuery.data!.aiEnabled)}
                className={`rounded px-3 py-1.5 font-semibold text-white ${
                  aiQuery.data.aiEnabled ? 'bg-emerald-600' : 'bg-slate-600'
                }`}
              >
                {aiQuery.data.aiEnabled ? 'Enabled' : 'Disabled'}
              </button>
            )}
          </div>

          <div className="rounded border border-border bg-canvas p-3 flex items-center justify-between">
            <div>
              <p className="font-semibold text-sm">Hybrid pgvector RAG Retrieval</p>
              <p className="text-muted mt-0.5">
                Strategy: {ragQuery.data?.defaultStrategy ?? 'HYBRID'} &bull; Top-K: {ragQuery.data?.topK ?? 5}
              </p>
            </div>
            {ragQuery.data && (
              <button
                type="button"
                onClick={() => toggleRagMut.mutate(!ragQuery.data!.ragEnabled)}
                className={`rounded px-3 py-1.5 font-semibold text-white ${
                  ragQuery.data.ragEnabled ? 'bg-emerald-600' : 'bg-slate-600'
                }`}
              >
                {ragQuery.data.ragEnabled ? 'Enabled' : 'Disabled'}
              </button>
            )}
          </div>
        </Card>
      )}

      {/* Team Members */}
      <Card className="space-y-4">
        <h2 className="text-sm font-semibold">Project Members ({membersQuery.data?.length ?? 0})</h2>
        {isOwner && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              inviteMut.mutate();
            }}
            className="flex flex-col sm:flex-row gap-2 text-xs"
          >
            <input
              required
              type="email"
              aria-label="Member email"
              value={inviteEmail}
              onChange={(e) => setInviteEmail(e.target.value)}
              placeholder="teammate@company.com"
              className="flex-1 rounded border border-border bg-canvas px-3 py-1.5"
            />
            <select
              aria-label="Member role"
              value={inviteRole}
              onChange={(e) => setInviteRole(e.target.value as 'MAINTAINER' | 'RESPONDER' | 'VIEWER')}
              className="rounded border border-border bg-canvas px-3 py-1.5"
            >
              <option value="MAINTAINER">MAINTAINER</option>
              <option value="RESPONDER">RESPONDER</option>
              <option value="VIEWER">VIEWER</option>
            </select>
            <button
              type="submit"
              disabled={inviteMut.isPending}
              className="inline-flex items-center gap-1.5 rounded bg-blue-600 hover:bg-blue-500 px-3 py-1.5 font-semibold text-white"
            >
              <UserPlus className="h-3.5 w-3.5" /> Add Member
            </button>
          </form>
        )}

        <div className="divide-y divide-border text-xs">
          {(membersQuery.data ?? []).map((m) => (
            <div key={m.userId} className="py-2.5 flex items-center justify-between">
              <div>
                <p className="font-semibold">{m.firstName} {m.lastName}</p>
                <p className="text-muted">{m.email}</p>
              </div>
              <span className="font-mono rounded border border-border bg-canvas px-2 py-0.5">{m.role}</span>
            </div>
          ))}
        </div>
      </Card>
    </div>
  );
}
