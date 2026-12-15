import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Monitor, Moon, Sun, UserPlus } from 'lucide-react';
import { clsx } from 'clsx';
import { useProject } from '@/context/ProjectContext';
import { useTheme, type ColorSchemePreference } from '@/context/ThemeContext';
import { analysisApi, knowledgeApi, projectApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, RoleBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, PageHeader, PaginationBar } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { useResolvedProjectId } from '@/shared/hooks/useProjectPath';

type SettingsTab = 'general' | 'members' | 'ai-rag' | 'audit';

export function ProjectSettingsPage({ initialTab = 'general' }: { initialTab?: SettingsTab }) {
  const { activeProject, refetchProjects } = useProject();
  const projectId = useResolvedProjectId();
  const { scheme, resolvedScheme, setScheme } = useTheme();
  const queryClient = useQueryClient();

  const isOwner = activeProject?.currentUserRole === 'OWNER';
  const canConfig = isOwner || activeProject?.currentUserRole === 'MAINTAINER';

  const [tab, setTab] = useState<SettingsTab>(initialTab);
  const [projName, setProjName] = useState(activeProject?.name || '');
  const [projDesc, setProjDesc] = useState(activeProject?.description || '');
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<'MAINTAINER' | 'RESPONDER' | 'VIEWER'>('RESPONDER');
  const [newOwnerId, setNewOwnerId] = useState('');
  const [auditPage, setAuditPage] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [confirmRemoveId, setConfirmRemoveId] = useState<string | null>(null);
  const [confirmTransferOpen, setConfirmTransferOpen] = useState(false);

  useEffect(() => {
    setTab(initialTab);
  }, [initialTab]);

  useEffect(() => {
    if (activeProject) {
      setProjName(activeProject.name);
      setProjDesc(activeProject.description || '');
    }
  }, [activeProject]);

  const [aiProvider, setAiProvider] = useState('OPENAI');
  const [aiModel, setAiModel] = useState('');
  const [aiBudget, setAiBudget] = useState(500000);
  const [aiJobsPerDay, setAiJobsPerDay] = useState(50);
  const [ragStrategy, setRagStrategy] = useState<'HYBRID' | 'SEMANTIC' | 'KEYWORD'>('HYBRID');
  const [ragTopK, setRagTopK] = useState(5);

  const membersQuery = useQuery({
    queryKey: ['project', projectId, 'members'],
    queryFn: () => projectApi.listMembers(projectId!),
    enabled: Boolean(projectId),
  });

  const aiQuery = useQuery({
    queryKey: ['project', projectId, 'ai-settings'],
    queryFn: () => analysisApi.getSettings(projectId!),
    enabled: canConfig && Boolean(projectId),
  });

  const ragQuery = useQuery({
    queryKey: ['project', projectId, 'rag-settings'],
    queryFn: () => knowledgeApi.getSettings(projectId!),
    enabled: canConfig && Boolean(projectId),
  });

  useEffect(() => {
    if (aiQuery.data) {
      setAiProvider(aiQuery.data.preferredProvider || 'OPENAI');
      setAiModel(aiQuery.data.preferredModel || '');
      setAiBudget(aiQuery.data.monthlyTokenBudget ?? 500000);
      setAiJobsPerDay(aiQuery.data.maxJobsPerDay ?? 50);
    }
  }, [aiQuery.data]);

  useEffect(() => {
    if (ragQuery.data) {
      setRagStrategy(ragQuery.data.defaultStrategy || 'HYBRID');
      setRagTopK(ragQuery.data.topK ?? 5);
    }
  }, [ragQuery.data]);

  const auditQuery = useQuery({
    queryKey: ['audit', projectId, auditPage],
    queryFn: () => projectApi.auditLogs(projectId!, auditPage, 25),
    enabled: Boolean(projectId && tab === 'audit'),
  });

  const updateProjectMut = useMutation({
    mutationFn: () =>
      projectApi.update(projectId!, {
        name: projName.trim(),
        description: projDesc.trim() || undefined,
      }),
    onSuccess: () => {
      setError(null);
      void refetchProjects();
      void queryClient.invalidateQueries({ queryKey: ['projects'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to update project'),
  });

  const inviteMut = useMutation({
    mutationFn: () => projectApi.addMember(projectId!, { email: inviteEmail.trim(), role: inviteRole }),
    onSuccess: () => {
      setInviteEmail('');
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['project', projectId, 'members'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to add member'),
  });

  const updateMemberRoleMut = useMutation({
    mutationFn: ({ userId, role }: { userId: string; role: string }) =>
      projectApi.updateMemberRole(projectId!, userId, role),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['project', projectId, 'members'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to update member role'),
  });

  const removeMemberMut = useMutation({
    mutationFn: (userId: string) => projectApi.removeMember(projectId!, userId),
    onSuccess: () => {
      setConfirmRemoveId(null);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['project', projectId, 'members'] });
    },
    onError: (err) => {
      setConfirmRemoveId(null);
      setError(err instanceof ApiError ? err.message : 'Failed to remove member');
    },
  });

  const transferMut = useMutation({
    mutationFn: () => projectApi.transferOwnership(projectId!, newOwnerId),
    onSuccess: () => {
      setConfirmTransferOpen(false);
      setNewOwnerId('');
      void refetchProjects();
      void queryClient.invalidateQueries({ queryKey: ['project', projectId, 'members'] });
    },
    onError: (err) => {
      setConfirmTransferOpen(false);
      setError(err instanceof ApiError ? err.message : 'Ownership transfer failed');
    },
  });

  const toggleAiMut = useMutation({
    mutationFn: (payload: Partial<import('@/types/api').ProjectAiSettings>) =>
      analysisApi.updateSettings(projectId!, payload),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['project', projectId, 'ai-settings'] }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to save AI settings'),
  });

  const toggleRagMut = useMutation({
    mutationFn: (payload: Partial<import('@/types/api').ProjectRagSettings>) =>
      knowledgeApi.updateSettings(projectId!, payload),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['project', projectId, 'rag-settings'] }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to save RAG settings'),
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project first." />;
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Project, Team & Workspace Settings"
        subtitle="Project RBAC members, AI & RAG governance policies, audit history & console theme"
      />

      <div className="flex flex-wrap gap-1 border-b border-border pb-2" role="tablist" aria-label="Settings tabs">
        {[
          { id: 'general', label: 'General & Appearance' },
          { id: 'members', label: `Members (${membersQuery.data?.length ?? 0})` },
          ...(canConfig ? [{ id: 'ai-rag', label: 'AI & RAG Governance' }] : []),
          { id: 'audit', label: 'Project Audit Log' },
        ].map((t) => (
          <button
            key={t.id}
            type="button"
            role="tab"
            aria-selected={tab === t.id}
            onClick={() => setTab(t.id as SettingsTab)}
            className={clsx(
              'rounded-md px-3 py-1.5 text-xs font-semibold transition-colors duration-150',
              tab === t.id ? 'bg-accent text-fg border border-border' : 'text-muted hover:text-fg border border-transparent',
            )}
          >
            {t.label}
          </button>
        ))}
      </div>

      {error && <ErrorPanel message={error} />}

      {tab === 'general' && (
        <div className="space-y-4">
          {canConfig && activeProject && (
            <Card className="space-y-3 max-w-2xl">
              <h2 className="text-sm font-semibold">Project Details</h2>
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  updateProjectMut.mutate();
                }}
                className="space-y-3 text-xs"
              >
                <label className="block space-y-1 text-muted">
                  <span>Project Name</span>
                  <input
                    className="field"
                    required
                    value={projName}
                    onChange={(e) => setProjName(e.target.value)}
                  />
                </label>
                <label className="block space-y-1 text-muted">
                  <span>Description</span>
                  <input
                    className="field"
                    value={projDesc}
                    onChange={(e) => setProjDesc(e.target.value)}
                  />
                </label>
                <button type="submit" disabled={updateProjectMut.isPending} className="primary">
                  Save Project
                </button>
              </form>
            </Card>
          )}

          <Card className="max-w-2xl">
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
                  className={clsx(
                    'inline-flex items-center gap-2 rounded-md border px-3 py-2 font-medium transition-colors duration-150',
                    scheme === id
                      ? 'border-border-strong bg-accent text-fg'
                      : 'border-border bg-canvas text-muted hover:text-fg',
                  )}
                >
                  <Icon className="h-4 w-4" aria-hidden="true" />
                  {label}
                </button>
              ))}
            </div>
          </Card>
        </div>
      )}

      {tab === 'members' && (
        <div className="space-y-4">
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
                  className="field flex-1 text-xs"
                />
                <select
                  aria-label="Member role"
                  value={inviteRole}
                  onChange={(e) => setInviteRole(e.target.value as 'MAINTAINER' | 'RESPONDER' | 'VIEWER')}
                  className="field w-auto text-xs"
                >
                  <option value="MAINTAINER">MAINTAINER</option>
                  <option value="RESPONDER">RESPONDER</option>
                  <option value="VIEWER">VIEWER</option>
                </select>
                <button type="submit" disabled={inviteMut.isPending} className="primary">
                  <UserPlus className="h-3.5 w-3.5" aria-hidden="true" /> Add Member
                </button>
              </form>
            )}

            <div className="divide-y divide-border text-xs">
              {(membersQuery.data ?? []).map((m) => (
                <div key={m.userId} className="py-2.5 flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <p className="font-semibold">
                      {m.firstName} {m.lastName}
                    </p>
                    <p className="text-muted">{m.email}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    {isOwner && m.role !== 'OWNER' ? (
                      <>
                        <select
                          aria-label={`Role for ${m.email}`}
                          value={m.role}
                          disabled={updateMemberRoleMut.isPending}
                          onChange={(e) => updateMemberRoleMut.mutate({ userId: m.userId, role: e.target.value })}
                          className="field w-auto font-mono text-xs py-1"
                        >
                          <option value="MAINTAINER">MAINTAINER</option>
                          <option value="RESPONDER">RESPONDER</option>
                          <option value="VIEWER">VIEWER</option>
                        </select>
                        <button
                          type="button"
                          disabled={removeMemberMut.isPending}
                          onClick={() => setConfirmRemoveId(m.userId)}
                          className="danger"
                        >
                          Remove
                        </button>
                      </>
                    ) : (
                      <RoleBadge role={m.role} />
                    )}
                  </div>
                </div>
              ))}
            </div>
          </Card>

          {isOwner && (
            <Card className="space-y-3 border-amber-500/35">
              <h2 className="text-sm font-semibold text-amber-300">Transfer Project Ownership</h2>
              <p className="text-xs text-muted">
                Transferring ownership grants OWNER privileges to another member and demotes your role to MAINTAINER.
              </p>
              <div className="flex flex-wrap gap-2">
                <select
                  aria-label="New owner"
                  className="field w-auto text-xs"
                  value={newOwnerId}
                  onChange={(e) => setNewOwnerId(e.target.value)}
                >
                  <option value="">Choose a member...</option>
                  {membersQuery.data
                    ?.filter((m) => m.role !== 'OWNER')
                    .map((m) => (
                      <option key={m.userId} value={m.userId}>
                        {m.firstName} {m.lastName} ({m.email})
                      </option>
                    ))}
                </select>
                <button
                  type="button"
                  disabled={!newOwnerId || transferMut.isPending}
                  onClick={() => setConfirmTransferOpen(true)}
                  className="danger"
                >
                  Transfer ownership
                </button>
              </div>
            </Card>
          )}
        </div>
      )}

      {tab === 'ai-rag' && canConfig && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
          <Card className="space-y-3">
            <div className="flex items-center justify-between">
              <div>
                <h2 className="text-sm font-semibold">AI Root Cause Analysis</h2>
                <p className="text-muted mt-0.5">
                  Provider: {aiQuery.data?.preferredProvider ?? 'DEFAULT'} &bull; Model:{' '}
                  {aiQuery.data?.preferredModel || 'default'}
                </p>
              </div>
              {aiQuery.data && (
                <button
                  type="button"
                  onClick={() => toggleAiMut.mutate({ aiEnabled: !aiQuery.data!.aiEnabled })}
                  className={aiQuery.data.aiEnabled ? 'primary bg-emerald-600 hover:bg-emerald-500' : 'secondary'}
                >
                  {aiQuery.data.aiEnabled ? 'Enabled' : 'Disabled'}
                </button>
              )}
            </div>
            {aiQuery.data && (
              <div className="space-y-2 border-t border-border pt-3">
                <p className="text-muted">
                  Monthly Token Budget:{' '}
                  <strong className="text-fg tabular-nums">
                    {aiQuery.data.monthlyTokenBudget?.toLocaleString() ?? '—'}
                  </strong>{' '}
                  &bull; Max Jobs/Day:{' '}
                  <strong className="text-fg tabular-nums">{aiQuery.data.maxJobsPerDay ?? '—'}</strong>
                </p>
                <label className="inline-flex items-center gap-2 text-muted cursor-pointer">
                  <input
                    type="checkbox"
                    checked={aiQuery.data.autoAnalysisEnabled}
                    onChange={(e) => toggleAiMut.mutate({ autoAnalysisEnabled: e.target.checked })}
                  />
                  <span>Auto-schedule AI investigation for eligible incident severities</span>
                </label>

                <form
                  className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 pt-2"
                  onSubmit={(e) => {
                    e.preventDefault();
                    toggleAiMut.mutate({
                      preferredProvider: aiProvider,
                      preferredModel: aiModel.trim() || undefined,
                      monthlyTokenBudget: aiBudget,
                      maxJobsPerDay: aiJobsPerDay,
                    });
                  }}
                >
                  <label className="space-y-1 text-muted">
                    <span>Provider</span>
                    <select
                      aria-label="Preferred AI provider"
                      className="field text-xs"
                      value={aiProvider}
                      onChange={(e) => setAiProvider(e.target.value)}
                    >
                      <option value="OPENAI">OPENAI</option>
                      <option value="OLLAMA">OLLAMA</option>
                    </select>
                  </label>
                  <label className="space-y-1 text-muted">
                    <span>Preferred Model</span>
                    <input
                      aria-label="Preferred AI model"
                      className="field text-xs font-mono"
                      placeholder="e.g., gpt-4o-mini"
                      value={aiModel}
                      onChange={(e) => setAiModel(e.target.value)}
                    />
                  </label>
                  <label className="space-y-1 text-muted">
                    <span>Monthly Token Budget</span>
                    <input
                      type="number"
                      min={1000}
                      className="field text-xs"
                      value={aiBudget}
                      onChange={(e) => setAiBudget(Number(e.target.value))}
                    />
                  </label>
                  <label className="space-y-1 text-muted">
                    <span>Max Jobs / Day</span>
                    <input
                      type="number"
                      min={1}
                      className="field text-xs"
                      value={aiJobsPerDay}
                      onChange={(e) => setAiJobsPerDay(Number(e.target.value))}
                    />
                  </label>
                  <div className="sm:col-span-2">
                    <button type="submit" disabled={toggleAiMut.isPending} className="primary">
                      Save AI Governance
                    </button>
                  </div>
                </form>
              </div>
            )}
          </Card>

          <Card className="space-y-3">
            <div className="flex items-center justify-between">
              <div>
                <h2 className="text-sm font-semibold">Hybrid pgvector RAG Retrieval</h2>
                <p className="text-muted mt-0.5">
                  Strategy: {ragQuery.data?.defaultStrategy ?? 'HYBRID'} &bull; Top-K: {ragQuery.data?.topK ?? 5}
                </p>
              </div>
              {ragQuery.data && (
                <button
                  type="button"
                  onClick={() => toggleRagMut.mutate({ ragEnabled: !ragQuery.data!.ragEnabled })}
                  className={ragQuery.data.ragEnabled ? 'primary bg-emerald-600 hover:bg-emerald-500' : 'secondary'}
                >
                  {ragQuery.data.ragEnabled ? 'Enabled' : 'Disabled'}
                </button>
              )}
            </div>
            {ragQuery.data && (
              <div className="space-y-3 border-t border-border pt-3">
                <label className="inline-flex items-center gap-2 text-muted cursor-pointer">
                  <input
                    type="checkbox"
                    checked={ragQuery.data.autoIndexIncidents}
                    onChange={(e) => toggleRagMut.mutate({ autoIndexIncidents: e.target.checked })}
                  />
                  <span>Auto-index resolved incident summaries as historical knowledge</span>
                </label>
                <form
                  className="grid grid-cols-1 sm:grid-cols-2 gap-2.5"
                  onSubmit={(e) => {
                    e.preventDefault();
                    toggleRagMut.mutate({ defaultStrategy: ragStrategy, topK: ragTopK });
                  }}
                >
                  <label className="space-y-1 text-muted">
                    <span>Default Strategy</span>
                    <select
                      aria-label="Default RAG strategy"
                      className="field text-xs"
                      value={ragStrategy}
                      onChange={(e) => setRagStrategy(e.target.value as 'HYBRID' | 'SEMANTIC' | 'KEYWORD')}
                    >
                      <option value="HYBRID">HYBRID (RRF)</option>
                      <option value="SEMANTIC">SEMANTIC</option>
                      <option value="KEYWORD">KEYWORD</option>
                    </select>
                  </label>
                  <label className="space-y-1 text-muted">
                    <span>Retrieval Top-K</span>
                    <input
                      type="number"
                      min={1}
                      max={20}
                      className="field text-xs"
                      value={ragTopK}
                      onChange={(e) => setRagTopK(Number(e.target.value))}
                    />
                  </label>
                  <div className="sm:col-span-2">
                    <button type="submit" disabled={toggleRagMut.isPending} className="primary">
                      Save RAG Policy
                    </button>
                  </div>
                </form>
              </div>
            )}
          </Card>
        </div>
      )}

      {tab === 'audit' && (
        <Card className="space-y-3">
          <h2 className="text-sm font-semibold">Security & Operational Audit Log</h2>
          {auditQuery.isPending ? (
            <p className="text-xs text-muted">Loading audit events...</p>
          ) : auditQuery.error ? (
            <ErrorPanel message={(auditQuery.error as Error).message} />
          ) : (auditQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="No audit events" description="Project operations will be recorded here." />
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-border text-muted uppercase text-[11px]">
                    <tr>
                      <th className="py-2 pr-3">Timestamp</th>
                      <th className="py-2 pr-3">Action</th>
                      <th className="py-2 pr-3">Outcome</th>
                      <th className="py-2">Acting User ID</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border/80">
                    {auditQuery.data!.content.map((entry) => (
                      <tr key={entry.id}>
                        <td className="py-2 pr-3 tabular-nums text-muted">{formatDateTime(entry.createdAt)}</td>
                        <td className="py-2 pr-3 font-mono text-fg">{entry.action}</td>
                        <td className="py-2 pr-3">
                          <StatusBadge status={entry.outcome} />
                        </td>
                        <td className="py-2 font-mono text-[11px] text-muted">{entry.actingUserId}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <PaginationBar
                page={auditPage}
                totalPages={auditQuery.data?.totalPages}
                onPageChange={setAuditPage}
              />
            </>
          )}
        </Card>
      )}

      <ConfirmDialog
        open={confirmRemoveId !== null}
        title="Remove Project Member?"
        description="This user will immediately lose all access to project incidents, logs, services, and knowledge documents."
        confirmLabel="Remove Member"
        pending={removeMemberMut.isPending}
        onConfirm={() => confirmRemoveId && removeMemberMut.mutate(confirmRemoveId)}
        onCancel={() => setConfirmRemoveId(null)}
      />

      <ConfirmDialog
        open={confirmTransferOpen}
        title="Transfer Project Ownership?"
        description="You will lose OWNER privileges and be reassigned as MAINTAINER. This action takes effect immediately."
        confirmLabel="Transfer Ownership"
        pending={transferMut.isPending}
        onConfirm={() => transferMut.mutate()}
        onCancel={() => setConfirmTransferOpen(false)}
      />
    </div>
  );
}
