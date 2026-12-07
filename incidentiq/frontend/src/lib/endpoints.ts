import { apiRequest } from '@/lib/apiClient';
import type {
  AiDashboardSummary,
  AnalysisEvidence,
  AnalysisResult,
  AuthTokens,
  CursorPage,
  DashboardOverview,
  DetectionRule,
  Incident,
  IncidentComment,
  IncidentTimelineEntry,
  IncidentTrendsReport,
  KnowledgeDocument,
  KnowledgeSearchResult,
  KnowledgeStatistics,
  LogDetail,
  LogSummary,
  LogVolumeReport,
  MonitoredService,
  NotificationDeliveryItem,
  NotificationIntegration,
  NotificationItem,
  NotificationPreference,
  PagedResponse,
  ProjectAiSettings,
  ProjectMember,
  ProjectRagSettings,
  ProjectSummary,
  ResponseMetricsSummary,
  ServiceCredential,
  ServiceHealthSummary,
  UserProfile,
} from '@/types/api';

export const authApi = {
  login: (payload: { email: string; password: string }) =>
    apiRequest<AuthTokens>('/api/v1/auth/login', { method: 'POST', body: JSON.stringify(payload), skipAuth: true }),
  register: (payload: { firstName: string; lastName: string; email: string; password: string }) =>
    apiRequest<UserProfile>('/api/v1/auth/register', { method: 'POST', body: JSON.stringify(payload), skipAuth: true }),
  logout: (refreshToken: string) =>
    apiRequest<void>('/api/v1/auth/logout', { method: 'POST', body: JSON.stringify({ refreshToken }), retryOn401: false }),
  me: () => apiRequest<UserProfile>('/api/v1/users/me'),
};

export const projectApi = {
  list: () => apiRequest<PagedResponse<ProjectSummary>>('/api/v1/projects?size=50'),
  create: (payload: { name: string; description?: string }) =>
    apiRequest<ProjectSummary>('/api/v1/projects', { method: 'POST', body: JSON.stringify(payload) }),
  listMembers: (projectId: string) => apiRequest<ProjectMember[]>(`/api/v1/projects/${projectId}/members`),
  addMember: (projectId: string, payload: { email: string; role: string }) =>
    apiRequest<ProjectMember>(`/api/v1/projects/${projectId}/members`, { method: 'POST', body: JSON.stringify(payload) }),
  updateMemberRole: (projectId: string, userId: string, role: string) =>
    apiRequest<ProjectMember>(`/api/v1/projects/${projectId}/members/${userId}`, {
      method: 'PATCH',
      body: JSON.stringify({ role }),
    }),
  removeMember: (projectId: string, userId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/members/${userId}`, { method: 'DELETE' }),
};

export const serviceApi = {
  list: (projectId: string) => apiRequest<PagedResponse<MonitoredService>>(`/api/v1/projects/${projectId}/services?size=100`),
  register: (
    projectId: string,
    payload: { name: string; description?: string; environment: string; technologyStack?: string; serviceVersion?: string }
  ) => apiRequest<MonitoredService>(`/api/v1/projects/${projectId}/services`, { method: 'POST', body: JSON.stringify(payload) }),
  listCredentials: (projectId: string, serviceId: string) =>
    apiRequest<ServiceCredential[]>(`/api/v1/projects/${projectId}/services/${serviceId}/credentials`),
  createCredential: (projectId: string, serviceId: string, payload: { name: string; expiresInDays: number }) =>
    apiRequest<ServiceCredential>(`/api/v1/projects/${projectId}/services/${serviceId}/credentials`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  revokeCredential: (projectId: string, serviceId: string, credentialId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/services/${serviceId}/credentials/${credentialId}`, {
      method: 'DELETE',
    }),
};

export const logApi = {
  search: (projectId: string, params: Record<string, string | undefined>) => {
    const qs = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
      if (v) qs.set(k, v);
    });
    return apiRequest<CursorPage<LogSummary>>(`/api/v1/projects/${projectId}/logs?${qs.toString()}`);
  },
  detail: (projectId: string, logId: string) => apiRequest<LogDetail>(`/api/v1/projects/${projectId}/logs/${logId}`),
};

export const detectionApi = {
  listRules: (projectId: string) => apiRequest<PagedResponse<DetectionRule>>(`/api/v1/projects/${projectId}/detection-rules?size=100`),
  initDefaults: (projectId: string) =>
    apiRequest<DetectionRule[]>(`/api/v1/projects/${projectId}/detection-rules/defaults`, { method: 'POST' }),
  simulateRule: (projectId: string, ruleId: string, windowHours: number) =>
    apiRequest<{ matchedCount: number; wouldTriggerEpisode: boolean; sampleLogIds: string[] }>(
      `/api/v1/projects/${projectId}/detection-rules/${ruleId}/simulate`,
      { method: 'POST', body: JSON.stringify({ windowHours }) }
    ),
};

export const incidentApi = {
  list: (projectId: string, params: Record<string, string | undefined>) => {
    const qs = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
      if (v) qs.set(k, v);
    });
    return apiRequest<PagedResponse<Incident>>(`/api/v1/projects/${projectId}/incidents?${qs.toString()}`);
  },
  get: (projectId: string, incidentId: string) => apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}`),
  create: (projectId: string, payload: { serviceId: string; title: string; description?: string; severity: string }) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents`, {
      method: 'POST',
      headers: { 'Idempotency-Key': crypto.randomUUID() },
      body: JSON.stringify(payload),
    }),
  acknowledge: (projectId: string, incidentId: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/acknowledge`, {
      method: 'POST',
      body: JSON.stringify({ expectedVersion }),
    }),
  assign: (projectId: string, incidentId: string, assigneeUserId: string, reason: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/assign`, {
      method: 'POST',
      body: JSON.stringify({ assigneeUserId, reason, expectedVersion }),
    }),
  investigate: (projectId: string, incidentId: string, investigationSummary: string, suspectedCause: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/investigate`, {
      method: 'POST',
      body: JSON.stringify({ investigationSummary, suspectedCause, expectedVersion }),
    }),
  mitigate: (projectId: string, incidentId: string, summary: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/mitigate`, {
      method: 'POST',
      body: JSON.stringify({ summary, expectedVersion }),
    }),
  resolve: (projectId: string, incidentId: string, summary: string, rootCauseConfirmed: boolean, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/resolve`, {
      method: 'POST',
      body: JSON.stringify({ summary, rootCauseConfirmed, expectedVersion }),
    }),
  reopen: (projectId: string, incidentId: string, reason: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/reopen`, {
      method: 'POST',
      body: JSON.stringify({ reason, expectedVersion }),
    }),
  timeline: (projectId: string, incidentId: string) =>
    apiRequest<{ content: IncidentTimelineEntry[] }>(`/api/v1/projects/${projectId}/incidents/${incidentId}/timeline`),
  comments: (projectId: string, incidentId: string) =>
    apiRequest<PagedResponse<IncidentComment>>(`/api/v1/projects/${projectId}/incidents/${incidentId}/comments?size=50`),
  addComment: (projectId: string, incidentId: string, content: string, commentType = 'INVESTIGATION_NOTE') =>
    apiRequest<IncidentComment>(`/api/v1/projects/${projectId}/incidents/${incidentId}/comments`, {
      method: 'POST',
      body: JSON.stringify({ commentType, content }),
    }),
};

export const analysisApi = {
  list: (projectId: string, incidentId: string) =>
    apiRequest<PagedResponse<AnalysisResult>>(`/api/v1/projects/${projectId}/incidents/${incidentId}/analyses?size=20`),
  trigger: (projectId: string, incidentId: string, reason?: string) =>
    apiRequest<{ jobId: string; status: string }>(`/api/v1/projects/${projectId}/incidents/${incidentId}/analyses`, {
      method: 'POST',
      headers: { 'Idempotency-Key': crypto.randomUUID() },
      body: JSON.stringify({ investigationType: 'ROOT_CAUSE_ANALYSIS', reason }),
    }),
  evidence: (projectId: string, incidentId: string, analysisId: string) =>
    apiRequest<AnalysisEvidence[]>(`/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/${analysisId}/evidence`),
  feedback: (
    projectId: string,
    incidentId: string,
    analysisId: string,
    payload: { feedbackType: 'HELPFUL' | 'INCORRECT_HYPOTHESIS'; rating: number; comments?: string }
  ) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/${analysisId}/feedback`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getSettings: (projectId: string) => apiRequest<ProjectAiSettings>(`/api/v1/projects/${projectId}/ai/settings`),
  updateSettings: (projectId: string, payload: Partial<ProjectAiSettings>) =>
    apiRequest<ProjectAiSettings>(`/api/v1/projects/${projectId}/ai/settings`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
};

export const knowledgeApi = {
  listDocuments: (projectId: string) =>
    apiRequest<PagedResponse<KnowledgeDocument>>(`/api/v1/projects/${projectId}/knowledge/documents?size=50`),
  createTextDocument: (
    projectId: string,
    payload: { title: string; description?: string; documentType: string; category: string; content: string; environment?: string }
  ) =>
    apiRequest<{ document: KnowledgeDocument }>(`/api/v1/projects/${projectId}/knowledge/documents`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  uploadFile: (projectId: string, formData: FormData) =>
    apiRequest<{ document: KnowledgeDocument }>(`/api/v1/projects/${projectId}/knowledge/documents/upload`, {
      method: 'POST',
      body: formData,
    }),
  verifyDocument: (projectId: string, documentId: string, status: string) =>
    apiRequest<KnowledgeDocument>(`/api/v1/projects/${projectId}/knowledge/documents/${documentId}/verify?status=${status}`, {
      method: 'POST',
    }),
  reindexDocument: (projectId: string, documentId: string) =>
    apiRequest<unknown>(`/api/v1/projects/${projectId}/knowledge/documents/${documentId}/reindex`, { method: 'POST' }),
  deleteDocument: (projectId: string, documentId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/knowledge/documents/${documentId}`, { method: 'DELETE' }),
  search: (projectId: string, payload: { query: string; strategy: string; topK: number }) =>
    apiRequest<KnowledgeSearchResult>(`/api/v1/projects/${projectId}/knowledge/search`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  statistics: (projectId: string) => apiRequest<KnowledgeStatistics>(`/api/v1/projects/${projectId}/knowledge/statistics`),
  getSettings: (projectId: string) => apiRequest<ProjectRagSettings>(`/api/v1/projects/${projectId}/knowledge/settings`),
  updateSettings: (projectId: string, payload: Partial<ProjectRagSettings>) =>
    apiRequest<ProjectRagSettings>(`/api/v1/projects/${projectId}/knowledge/settings`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
};

export const notificationApi = {
  listInbox: (projectId?: string, status?: string) => {
    const qs = new URLSearchParams({ size: '30' });
    if (projectId) qs.set('projectId', projectId);
    if (status) qs.set('status', status);
    return apiRequest<PagedResponse<NotificationItem>>(`/api/v1/notifications?${qs.toString()}`);
  },
  unreadCount: (projectId?: string) =>
    apiRequest<{ unreadCount: number }>(`/api/v1/notifications/unread-count${projectId ? `?projectId=${projectId}` : ''}`),
  markRead: (id: string) => apiRequest<NotificationItem>(`/api/v1/notifications/${id}/read`, { method: 'POST' }),
  markAllRead: (projectId?: string) =>
    apiRequest<{ markedReadCount: number }>(`/api/v1/notifications/read-all${projectId ? `?projectId=${projectId}` : ''}`, {
      method: 'POST',
    }),
  getPreferences: (projectId?: string) =>
    apiRequest<NotificationPreference>(
      projectId ? `/api/v1/projects/${projectId}/notification-preferences` : '/api/v1/users/me/notification-preferences'
    ),
  updatePreferences: (projectId: string | undefined, payload: Partial<NotificationPreference>) =>
    apiRequest<NotificationPreference>(
      projectId ? `/api/v1/projects/${projectId}/notification-preferences` : '/api/v1/users/me/notification-preferences',
      { method: 'PUT', body: JSON.stringify(payload) }
    ),
  listIntegrations: (projectId: string) =>
    apiRequest<NotificationIntegration[]>(`/api/v1/projects/${projectId}/notifications/integrations`),
  createIntegration: (
    projectId: string,
    payload: {
      channelType: 'SLACK' | 'WEBHOOK';
      name: string;
      targetUrl: string;
      signingSecret?: string;
      subscribedEventTypes: string[];
      minimumSeverity: string;
      enabled: boolean;
    }
  ) =>
    apiRequest<NotificationIntegration>(`/api/v1/projects/${projectId}/notifications/integrations`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  deleteIntegration: (projectId: string, integrationId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/notifications/integrations/${integrationId}`, { method: 'DELETE' }),
  listDeliveries: (projectId: string) =>
    apiRequest<PagedResponse<NotificationDeliveryItem>>(`/api/v1/projects/${projectId}/notifications/deliveries?size=30`),
  retryDelivery: (projectId: string, deliveryId: string) =>
    apiRequest<NotificationDeliveryItem>(`/api/v1/projects/${projectId}/notifications/deliveries/${deliveryId}/retry`, {
      method: 'POST',
    }),
};

export const dashboardApi = {
  overview: (projectId: string, range: string) =>
    apiRequest<DashboardOverview>(`/api/v1/projects/${projectId}/dashboard/overview?range=${range}`),
  incidentTrends: (projectId: string, range: string) =>
    apiRequest<IncidentTrendsReport>(`/api/v1/projects/${projectId}/dashboard/incident-trends?range=${range}`),
  logVolume: (projectId: string, range: string) =>
    apiRequest<LogVolumeReport>(`/api/v1/projects/${projectId}/dashboard/log-volume?range=${range}`),
  serviceSummary: (projectId: string, range: string) =>
    apiRequest<ServiceHealthSummary[]>(`/api/v1/projects/${projectId}/dashboard/service-summary?range=${range}`),
  responseMetrics: (projectId: string, range: string) =>
    apiRequest<ResponseMetricsSummary>(`/api/v1/projects/${projectId}/dashboard/response-metrics?range=${range}`),
  aiSummary: (projectId: string, range: string) =>
    apiRequest<AiDashboardSummary>(`/api/v1/projects/${projectId}/dashboard/ai-summary?range=${range}`),
};
