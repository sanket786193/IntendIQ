import { apiRequest } from '@/lib/apiClient';
import type {
  AiDashboardSummary,
  AnalysisEvidence,
  AnalysisFeedback,
  AnalysisResult,
  AuthTokens,
  CursorPage,
  DashboardOverview,
  DetectionCandidate,
  DetectionEvidence,
  DetectionRule,
  Incident,
  IncidentAssignment,
  IncidentComment,
  IncidentEvidenceItem,
  IncidentPostmortem,
  IncidentRelationship,
  IncidentResolutionItem,
  IncidentStatistics,
  IncidentTimelineEntry,
  IncidentTrendsReport,
  IndexingJob,
  InvestigationJob,
  KnowledgeChunk,
  KnowledgeDocument,
  KnowledgeDocumentVersion,
  KnowledgeSearchResult,
  KnowledgeStatistics,
  LogDetail,
  LogSummary,
  LogVolumeReport,
  MonitoredService,
  NotificationDeliveryDetail,
  NotificationDeliveryItem,
  NotificationIntegration,
  NotificationItem,
  NotificationPreference,
  OpenApiSchemas,
  PagedResponse,
  ProjectAiSettings,
  ProjectAiUsage,
  ProjectAuditLog,
  ProjectMember,
  ProjectRagSettings,
  ProjectSummary,
  ResponseMetricsSummary,
  RuleSimulationResult,
  ServiceCredential,
  ServiceHealthSummary,
  UserProfile,
} from '@/types/api';

function buildParams(params: Record<string, string | number | boolean | undefined | null>) {
  const qs = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && String(v).trim() !== '') {
      qs.set(k, String(v));
    }
  });
  return qs.toString();
}

export const authApi = {
  login: (payload: { email: string; password: string }) =>
    apiRequest<AuthTokens>('/api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
      skipAuth: true,
    }),
  register: (payload: { firstName: string; lastName: string; email: string; password: string }) =>
    apiRequest<UserProfile>('/api/v1/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
      skipAuth: true,
    }),
  logout: (refreshToken: string) =>
    apiRequest<void>('/api/v1/auth/logout', {
      method: 'POST',
      body: JSON.stringify({ refreshToken }),
      retryOn401: false,
    }),
  changePassword: (payload: { currentPassword: string; newPassword: string }) =>
    apiRequest<void>('/api/v1/auth/change-password', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  me: () => apiRequest<UserProfile>('/api/v1/users/me'),
};

export const projectApi = {
  list: (status: 'ACTIVE' | 'ARCHIVED' = 'ACTIVE', search?: string, page = 0, size = 100) => {
    const q = buildParams({ status, search, page, size });
    return apiRequest<PagedResponse<ProjectSummary>>(`/api/v1/projects?${q}`);
  },
  get: (projectId: string) => apiRequest<ProjectSummary>(`/api/v1/projects/${projectId}`),
  create: (payload: { name: string; description?: string }) =>
    apiRequest<ProjectSummary>('/api/v1/projects', { method: 'POST', body: JSON.stringify(payload) }),
  update: (projectId: string, payload: { name: string; description?: string }) =>
    apiRequest<ProjectSummary>(`/api/v1/projects/${projectId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  archive: (projectId: string) =>
    apiRequest<ProjectSummary>(`/api/v1/projects/${projectId}/archive`, { method: 'POST' }),
  restore: (projectId: string) =>
    apiRequest<ProjectSummary>(`/api/v1/projects/${projectId}/restore`, { method: 'POST' }),
  listMembers: (projectId: string) => apiRequest<ProjectMember[]>(`/api/v1/projects/${projectId}/members`),
  addMember: (projectId: string, payload: { email: string; role: string }) =>
    apiRequest<ProjectMember>(`/api/v1/projects/${projectId}/members`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateMemberRole: (projectId: string, userId: string, role: string) =>
    apiRequest<ProjectMember>(`/api/v1/projects/${projectId}/members/${userId}`, {
      method: 'PATCH',
      body: JSON.stringify({ role }),
    }),
  removeMember: (projectId: string, userId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/members/${userId}`, { method: 'DELETE' }),
  transferOwnership: (projectId: string, newOwnerUserId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/transfer-ownership`, {
      method: 'POST',
      body: JSON.stringify({ newOwnerUserId }),
    }),
  auditLogs: (projectId: string, page = 0, size = 25) =>
    apiRequest<PagedResponse<ProjectAuditLog>>(`/api/v1/projects/${projectId}/audit-logs?page=${page}&size=${size}`),
};

export const serviceApi = {
  list: (
    projectId: string,
    params: { environment?: string; status?: string; search?: string; page?: number; size?: number } = {},
  ) => {
    const q = buildParams({ size: 100, ...params });
    return apiRequest<PagedResponse<MonitoredService>>(`/api/v1/projects/${projectId}/services?${q}`);
  },
  get: (projectId: string, serviceId: string) =>
    apiRequest<MonitoredService>(`/api/v1/projects/${projectId}/services/${serviceId}`),
  register: (
    projectId: string,
    payload: {
      name: string;
      description?: string;
      environment: string;
      technologyStack?: string;
      serviceVersion?: string;
    },
  ) =>
    apiRequest<MonitoredService>(`/api/v1/projects/${projectId}/services`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  update: (
    projectId: string,
    serviceId: string,
    payload: { name?: string; description?: string; technologyStack?: string; serviceVersion?: string },
  ) =>
    apiRequest<MonitoredService>(`/api/v1/projects/${projectId}/services/${serviceId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  enable: (projectId: string, serviceId: string) =>
    apiRequest<MonitoredService>(`/api/v1/projects/${projectId}/services/${serviceId}/enable`, {
      method: 'POST',
    }),
  disable: (projectId: string, serviceId: string) =>
    apiRequest<MonitoredService>(`/api/v1/projects/${projectId}/services/${serviceId}/disable`, {
      method: 'POST',
    }),
  archive: (projectId: string, serviceId: string) =>
    apiRequest<MonitoredService>(`/api/v1/projects/${projectId}/services/${serviceId}/archive`, {
      method: 'POST',
    }),
  listCredentials: (projectId: string, serviceId: string) =>
    apiRequest<ServiceCredential[]>(`/api/v1/projects/${projectId}/services/${serviceId}/credentials`),
  createCredential: (
    projectId: string,
    serviceId: string,
    payload: { name: string; expiresInDays: number },
  ) =>
    apiRequest<ServiceCredential>(`/api/v1/projects/${projectId}/services/${serviceId}/credentials`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  rotateCredential: (projectId: string, serviceId: string, credentialId: string, expiresInDays = 90) =>
    apiRequest<ServiceCredential>(
      `/api/v1/projects/${projectId}/services/${serviceId}/credentials/${credentialId}/rotate`,
      { method: 'POST', body: JSON.stringify({ expiresInDays }) },
    ),
  revokeCredential: (projectId: string, serviceId: string, credentialId: string) =>
    apiRequest<void>(
      `/api/v1/projects/${projectId}/services/${serviceId}/credentials/${credentialId}/revoke`,
      { method: 'POST' },
    ),
};

export const logApi = {
  search: (projectId: string, params: Record<string, string | undefined>, signal?: AbortSignal) => {
    const q = buildParams(params);
    return apiRequest<CursorPage<LogSummary>>(`/api/v1/projects/${projectId}/logs${q ? `?${q}` : ''}`, {
      signal,
    });
  },
  searchService: (
    projectId: string,
    serviceId: string,
    params: Record<string, string | undefined>,
    signal?: AbortSignal,
  ) => {
    const q = buildParams(params);
    return apiRequest<CursorPage<LogSummary>>(
      `/api/v1/projects/${projectId}/services/${serviceId}/logs${q ? `?${q}` : ''}`,
      { signal },
    );
  },
  detail: (projectId: string, logId: string) =>
    apiRequest<LogDetail>(`/api/v1/projects/${projectId}/logs/${logId}`),
  ingestWithApiKey: (
    apiKey: string,
    payload: {
      eventId: string;
      correlationId?: string;
      level: string;
      message: string;
      occurredAt: string;
      serviceVersion?: string;
      attributes?: Record<string, unknown>;
    },
  ) =>
    apiRequest<{
      eventId: string;
      logId: string;
      status: 'INGESTED' | 'DUPLICATE';
      ingestedAt: string;
    }>('/api/v1/logs/ingest', {
      method: 'POST',
      skipAuth: true,
      headers: { 'X-IncidentIQ-API-Key': apiKey },
      body: JSON.stringify(payload),
    }),
};

export const detectionApi = {
  listRules: (projectId: string, params: { type?: string; status?: string; page?: number; size?: number } = {}) => {
    const q = buildParams({ size: 100, ...params });
    return apiRequest<PagedResponse<DetectionRule>>(`/api/v1/projects/${projectId}/detection-rules?${q}`);
  },
  getRule: (projectId: string, ruleId: string) =>
    apiRequest<DetectionRule>(`/api/v1/projects/${projectId}/detection-rules/${ruleId}`),
  createRule: (projectId: string, payload: OpenApiSchemas['CreateDetectionRuleRequest']) =>
    apiRequest<DetectionRule>(`/api/v1/projects/${projectId}/detection-rules`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateRule: (projectId: string, ruleId: string, payload: OpenApiSchemas['UpdateDetectionRuleRequest']) =>
    apiRequest<DetectionRule>(`/api/v1/projects/${projectId}/detection-rules/${ruleId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  initDefaults: (projectId: string) =>
    apiRequest<DetectionRule[]>(`/api/v1/projects/${projectId}/detection-rules/defaults`, { method: 'POST' }),
  enableRule: (projectId: string, ruleId: string) =>
    apiRequest<DetectionRule>(`/api/v1/projects/${projectId}/detection-rules/${ruleId}/enable`, {
      method: 'POST',
    }),
  disableRule: (projectId: string, ruleId: string) =>
    apiRequest<DetectionRule>(`/api/v1/projects/${projectId}/detection-rules/${ruleId}/disable`, {
      method: 'POST',
    }),
  archiveRule: (projectId: string, ruleId: string) =>
    apiRequest<DetectionRule>(`/api/v1/projects/${projectId}/detection-rules/${ruleId}/archive`, {
      method: 'POST',
    }),
  suppressRule: (projectId: string, ruleId: string, suppressedUntil?: string) =>
    apiRequest<DetectionRule>(`/api/v1/projects/${projectId}/detection-rules/${ruleId}/suppress`, {
      method: 'POST',
      body: suppressedUntil ? JSON.stringify({ suppressedUntil }) : undefined,
    }),
  simulateRule: (projectId: string, ruleId: string, windowHours: number) => {
    const endTime = new Date();
    const startTime = new Date(endTime.getTime() - windowHours * 3600_000);
    return apiRequest<RuleSimulationResult>(`/api/v1/projects/${projectId}/detection-rules/${ruleId}/simulate`, {
      method: 'POST',
      body: JSON.stringify({
        startTime: startTime.toISOString(),
        endTime: endTime.toISOString(),
        maximumEvents: 1000,
      }),
    });
  },
  listDetections: (projectId: string, params: Record<string, string | number | undefined> = {}) => {
    const q = buildParams({ size: 25, ...params });
    return apiRequest<PagedResponse<DetectionCandidate>>(`/api/v1/projects/${projectId}/detections?${q}`);
  },
  getDetection: (projectId: string, candidateId: string) =>
    apiRequest<DetectionCandidate>(`/api/v1/projects/${projectId}/detections/${candidateId}`),
  getDetectionEvidence: (projectId: string, candidateId: string) =>
    apiRequest<DetectionEvidence[]>(`/api/v1/projects/${projectId}/detections/${candidateId}/evidence`),
};

export const incidentApi = {
  list: (projectId: string, params: Record<string, string | undefined>) => {
    const q = buildParams(params);
    return apiRequest<PagedResponse<Incident>>(`/api/v1/projects/${projectId}/incidents${q ? `?${q}` : ''}`);
  },
  get: (projectId: string, incidentId: string) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}`),
  create: (
    projectId: string,
    payload: { serviceId: string; title: string; description?: string; severity: string },
  ) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents`, {
      method: 'POST',
      headers: { 'Idempotency-Key': crypto.randomUUID() },
      body: JSON.stringify(payload),
    }),
  updateDetails: (
    projectId: string,
    incidentId: string,
    payload: {
      title?: string;
      description?: string;
      investigationSummary?: string;
      suspectedCause?: string;
      expectedVersion: number;
    },
  ) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  acknowledge: (projectId: string, incidentId: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/acknowledge`, {
      method: 'POST',
      body: JSON.stringify({ expectedVersion }),
    }),
  assign: (
    projectId: string,
    incidentId: string,
    assigneeUserId: string,
    reason: string,
    expectedVersion: number,
  ) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/assign`, {
      method: 'POST',
      body: JSON.stringify({ assigneeUserId, reason, expectedVersion }),
    }),
  unassign: (projectId: string, incidentId: string, reason: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/unassign`, {
      method: 'POST',
      body: JSON.stringify({ reason, expectedVersion }),
    }),
  investigate: (
    projectId: string,
    incidentId: string,
    investigationSummary: string,
    suspectedCause: string,
    expectedVersion: number,
  ) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/investigate`, {
      method: 'POST',
      body: JSON.stringify({ investigationSummary, suspectedCause, expectedVersion }),
    }),
  changeSeverity: (
    projectId: string,
    incidentId: string,
    severity: string,
    reason: string,
    expectedVersion: number,
  ) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/severity`, {
      method: 'POST',
      body: JSON.stringify({ severity, reason, expectedVersion }),
    }),
  mitigate: (projectId: string, incidentId: string, summary: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/mitigate`, {
      method: 'POST',
      body: JSON.stringify({ summary, expectedVersion }),
    }),
  resolve: (
    projectId: string,
    incidentId: string,
    summary: string,
    rootCauseConfirmed: boolean,
    expectedVersion: number,
    extra?: {
      rootCause?: string;
      resolutionCategory?: string;
      remediationActions?: string;
      preventionRecommendations?: string;
      followUpRequired?: boolean;
    },
  ) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/resolve`, {
      method: 'POST',
      body: JSON.stringify({
        summary,
        rootCauseStatus: rootCauseConfirmed ? 'CONFIRMED' : 'UNKNOWN',
        expectedVersion,
        ...extra,
      }),
    }),
  reopen: (projectId: string, incidentId: string, reason: string, expectedVersion: number) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/reopen`, {
      method: 'POST',
      body: JSON.stringify({ reason, expectedVersion }),
    }),
  timeline: (projectId: string, incidentId: string, page = 0) =>
    apiRequest<{ content: IncidentTimelineEntry[]; hasMore: boolean }>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/timeline?page=${page}`,
    ),
  assignments: (projectId: string, incidentId: string) =>
    apiRequest<IncidentAssignment[]>(`/api/v1/projects/${projectId}/incidents/${incidentId}/assignments`),
  relationships: (projectId: string, incidentId: string) =>
    apiRequest<IncidentRelationship[]>(`/api/v1/projects/${projectId}/incidents/${incidentId}/relationships`),
  linkIncidents: (
    projectId: string,
    incidentId: string,
    targetIncidentId: string,
    relationshipType: string,
    reason?: string,
  ) =>
    apiRequest<IncidentRelationship>(`/api/v1/projects/${projectId}/incidents/${incidentId}/relationships`, {
      method: 'POST',
      body: JSON.stringify({ targetIncidentId, relationshipType, reason }),
    }),
  mergeIncidents: (
    projectId: string,
    incidentId: string,
    targetIncidentId: string,
    reason: string,
    expectedVersion: number,
  ) =>
    apiRequest<Incident>(`/api/v1/projects/${projectId}/incidents/${incidentId}/merge`, {
      method: 'POST',
      body: JSON.stringify({ targetIncidentId, reason, expectedVersion }),
    }),
  comments: (projectId: string, incidentId: string) =>
    apiRequest<PagedResponse<IncidentComment>>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/comments?size=50`,
    ),
  addComment: (projectId: string, incidentId: string, content: string, commentType = 'INVESTIGATION_NOTE') =>
    apiRequest<IncidentComment>(`/api/v1/projects/${projectId}/incidents/${incidentId}/comments`, {
      method: 'POST',
      body: JSON.stringify({ commentType, content }),
    }),
  editComment: (
    projectId: string,
    incidentId: string,
    commentId: string,
    content: string,
    expectedVersion: number,
  ) =>
    apiRequest<IncidentComment>(`/api/v1/projects/${projectId}/incidents/${incidentId}/comments/${commentId}`, {
      method: 'PATCH',
      body: JSON.stringify({ content, expectedVersion }),
    }),
  redactComment: (projectId: string, incidentId: string, commentId: string) =>
    apiRequest<IncidentComment>(`/api/v1/projects/${projectId}/incidents/${incidentId}/comments/${commentId}`, {
      method: 'DELETE',
    }),
  evidence: (projectId: string, incidentId: string) =>
    apiRequest<IncidentEvidenceItem[]>(`/api/v1/projects/${projectId}/incidents/${incidentId}/evidence`),
  attachEvidence: (
    projectId: string,
    incidentId: string,
    payload: { evidenceType: string; sourceResourceId: string; summary?: string },
  ) =>
    apiRequest<IncidentEvidenceItem>(`/api/v1/projects/${projectId}/incidents/${incidentId}/evidence`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  resolutions: (projectId: string, incidentId: string) =>
    apiRequest<IncidentResolutionItem[]>(`/api/v1/projects/${projectId}/incidents/${incidentId}/resolutions`),
  getPostmortem: (projectId: string, incidentId: string) =>
    apiRequest<IncidentPostmortem>(`/api/v1/projects/${projectId}/incidents/${incidentId}/postmortem`),
  savePostmortem: (projectId: string, incidentId: string, payload: OpenApiSchemas['SavePostmortemRequest']) =>
    apiRequest<IncidentPostmortem>(`/api/v1/projects/${projectId}/incidents/${incidentId}/postmortem`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  statistics: (projectId: string, from?: string, to?: string) => {
    const q = buildParams({ from, to });
    return apiRequest<IncidentStatistics>(
      `/api/v1/projects/${projectId}/incidents/statistics${q ? `?${q}` : ''}`,
    );
  },
};

export const analysisApi = {
  list: (projectId: string, incidentId: string) =>
    apiRequest<PagedResponse<AnalysisResult>>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/analyses?size=20`,
    ),
  get: (projectId: string, incidentId: string, analysisId: string) =>
    apiRequest<AnalysisResult>(`/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/${analysisId}`),
  trigger: (projectId: string, incidentId: string, reason?: string) =>
    apiRequest<{ jobId: string; status: string }>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/analyses`,
      {
        method: 'POST',
        headers: { 'Idempotency-Key': crypto.randomUUID() },
        body: JSON.stringify({ investigationType: 'ROOT_CAUSE_ANALYSIS', reason }),
      },
    ),
  evidence: (projectId: string, incidentId: string, analysisId: string) =>
    apiRequest<AnalysisEvidence[]>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/${analysisId}/evidence`,
    ),
  feedback: (
    projectId: string,
    incidentId: string,
    analysisId: string,
    payload: {
      feedbackType: 'HELPFUL' | 'INCORRECT_HYPOTHESIS';
      rating: number;
      rejectedHypothesisId?: string;
      comments?: string;
    },
  ) =>
    apiRequest<AnalysisFeedback>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/${analysisId}/feedback`,
      {
        method: 'POST',
        body: JSON.stringify(payload),
      },
    ),
  listFeedback: (projectId: string, incidentId: string, analysisId: string) =>
    apiRequest<AnalysisFeedback[]>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/${analysisId}/feedback`,
    ),
  getJob: (projectId: string, incidentId: string, jobId: string) =>
    apiRequest<InvestigationJob>(`/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/jobs/${jobId}`),
  cancelJob: (projectId: string, incidentId: string, jobId: string, reason?: string) =>
    apiRequest<InvestigationJob>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/jobs/${jobId}/cancel`,
      { method: 'POST', body: JSON.stringify({ reason: reason || 'Cancelled by responder' }) },
    ),
  retryJob: (projectId: string, incidentId: string, jobId: string) =>
    apiRequest<InvestigationJob>(
      `/api/v1/projects/${projectId}/incidents/${incidentId}/analyses/jobs/${jobId}/retry`,
      { method: 'POST' },
    ),
  getSettings: (projectId: string) =>
    apiRequest<ProjectAiSettings>(`/api/v1/projects/${projectId}/ai/settings`),
  updateSettings: (projectId: string, payload: Partial<ProjectAiSettings>) =>
    apiRequest<ProjectAiSettings>(`/api/v1/projects/${projectId}/ai/settings`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  getUsage: (projectId: string, from?: string, to?: string) => {
    const q = buildParams({ from, to });
    return apiRequest<ProjectAiUsage>(`/api/v1/projects/${projectId}/ai/usage${q ? `?${q}` : ''}`);
  },
};

export const knowledgeApi = {
  listDocuments: (projectId: string, params: { documentType?: string; status?: string; page?: number; size?: number } = {}) => {
    const q = buildParams({ size: 50, ...params });
    return apiRequest<PagedResponse<KnowledgeDocument>>(`/api/v1/projects/${projectId}/knowledge/documents?${q}`);
  },
  getDocument: (projectId: string, documentId: string) =>
    apiRequest<KnowledgeDocument>(`/api/v1/projects/${projectId}/knowledge/documents/${documentId}`),
  createTextDocument: (
    projectId: string,
    payload: {
      title: string;
      description?: string;
      documentType: string;
      category: string;
      content: string;
      environment?: string;
      serviceId?: string;
    },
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
  updateDocument: (
    projectId: string,
    documentId: string,
    payload: OpenApiSchemas['UpdateKnowledgeDocumentRequest'],
  ) =>
    apiRequest<KnowledgeDocument>(`/api/v1/projects/${projectId}/knowledge/documents/${documentId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
  verifyDocument: (projectId: string, documentId: string, status: string) =>
    apiRequest<KnowledgeDocument>(
      `/api/v1/projects/${projectId}/knowledge/documents/${documentId}/verify?status=${status}`,
      { method: 'POST' },
    ),
  reindexDocument: (projectId: string, documentId: string) =>
    apiRequest<unknown>(`/api/v1/projects/${projectId}/knowledge/documents/${documentId}/reindex`, {
      method: 'POST',
    }),
  deleteDocument: (projectId: string, documentId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/knowledge/documents/${documentId}`, { method: 'DELETE' }),
  listVersions: (projectId: string, documentId: string) =>
    apiRequest<KnowledgeDocumentVersion[]>(
      `/api/v1/projects/${projectId}/knowledge/documents/${documentId}/versions`,
    ),
  listChunks: (projectId: string, documentId: string, page = 0, size = 20) =>
    apiRequest<PagedResponse<KnowledgeChunk>>(
      `/api/v1/projects/${projectId}/knowledge/documents/${documentId}/chunks?page=${page}&size=${size}`,
    ),
  listIndexingJobs: (projectId: string, documentId?: string, page = 0, size = 20) => {
    const q = buildParams({ documentId, page, size });
    return apiRequest<PagedResponse<IndexingJob>>(`/api/v1/projects/${projectId}/knowledge/indexing-jobs?${q}`);
  },
  getIndexingJob: (projectId: string, jobId: string) =>
    apiRequest<IndexingJob>(`/api/v1/projects/${projectId}/knowledge/indexing-jobs/${jobId}`),
  retryIndexingJob: (projectId: string, jobId: string) =>
    apiRequest<IndexingJob>(`/api/v1/projects/${projectId}/knowledge/indexing-jobs/${jobId}/retry`, {
      method: 'POST',
    }),
  cancelIndexingJob: (projectId: string, jobId: string, reason?: string) => {
    const q = buildParams({ reason });
    return apiRequest<IndexingJob>(
      `/api/v1/projects/${projectId}/knowledge/indexing-jobs/${jobId}/cancel${q ? `?${q}` : ''}`,
      { method: 'POST' },
    );
  },
  search: (
    projectId: string,
    payload: { query: string; strategy: string; topK: number; serviceId?: string; environment?: string },
  ) =>
    apiRequest<KnowledgeSearchResult>(`/api/v1/projects/${projectId}/knowledge/search`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  statistics: (projectId: string) =>
    apiRequest<KnowledgeStatistics>(`/api/v1/projects/${projectId}/knowledge/statistics`),
  getSettings: (projectId: string) =>
    apiRequest<ProjectRagSettings>(`/api/v1/projects/${projectId}/knowledge/settings`),
  updateSettings: (projectId: string, payload: Partial<ProjectRagSettings>) =>
    apiRequest<ProjectRagSettings>(`/api/v1/projects/${projectId}/knowledge/settings`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
};

export const notificationApi = {
  listInbox: (projectId?: string, status?: string, page = 0, size = 30) => {
    const q = buildParams({ projectId, status, page, size });
    return apiRequest<PagedResponse<NotificationItem>>(`/api/v1/notifications?${q}`);
  },
  unreadCount: (projectId?: string) => {
    const q = buildParams({ projectId });
    return apiRequest<{ unreadCount: number }>(`/api/v1/notifications/unread-count${q ? `?${q}` : ''}`);
  },
  markRead: (id: string) =>
    apiRequest<NotificationItem>(`/api/v1/notifications/${id}/read`, { method: 'POST' }),
  markAllRead: (projectId?: string) => {
    const q = buildParams({ projectId });
    return apiRequest<{ markedReadCount: number }>(`/api/v1/notifications/read-all${q ? `?${q}` : ''}`, {
      method: 'POST',
    });
  },
  getPreferences: (projectId?: string) =>
    apiRequest<NotificationPreference>(
      projectId ? `/api/v1/projects/${projectId}/notification-preferences` : '/api/v1/users/me/notification-preferences',
    ),
  updatePreferences: (projectId: string | undefined, payload: Partial<NotificationPreference>) =>
    apiRequest<NotificationPreference>(
      projectId ? `/api/v1/projects/${projectId}/notification-preferences` : '/api/v1/users/me/notification-preferences',
      { method: 'PUT', body: JSON.stringify(payload) },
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
    },
  ) =>
    apiRequest<NotificationIntegration>(`/api/v1/projects/${projectId}/notifications/integrations`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateIntegration: (
    projectId: string,
    integrationId: string,
    payload: OpenApiSchemas['UpdateIntegrationRequest'],
  ) =>
    apiRequest<NotificationIntegration>(
      `/api/v1/projects/${projectId}/notifications/integrations/${integrationId}`,
      { method: 'PATCH', body: JSON.stringify(payload) },
    ),
  deleteIntegration: (projectId: string, integrationId: string) =>
    apiRequest<void>(`/api/v1/projects/${projectId}/notifications/integrations/${integrationId}`, {
      method: 'DELETE',
    }),
  listDeliveries: (projectId: string, page = 0, size = 30) =>
    apiRequest<PagedResponse<NotificationDeliveryItem>>(
      `/api/v1/projects/${projectId}/notifications/deliveries?page=${page}&size=${size}`,
    ),
  getDeliveryDetails: (projectId: string, deliveryId: string) =>
    apiRequest<NotificationDeliveryDetail>(
      `/api/v1/projects/${projectId}/notifications/deliveries/${deliveryId}`,
    ),
  retryDelivery: (projectId: string, deliveryId: string) =>
    apiRequest<NotificationDeliveryItem>(
      `/api/v1/projects/${projectId}/notifications/deliveries/${deliveryId}/retry`,
      { method: 'POST' },
    ),
};

export const dashboardApi = {
  overview: (projectId: string, range: string) =>
    apiRequest<DashboardOverview>(`/api/v1/projects/${projectId}/dashboard/overview?range=${range}`),
  incidentTrends: (projectId: string, range: string, filter = new URLSearchParams()) =>
    apiRequest<IncidentTrendsReport>(
      `/api/v1/projects/${projectId}/dashboard/incident-trends?range=${range}&${filter}`,
    ),
  logVolume: (projectId: string, range: string, filter = new URLSearchParams()) =>
    apiRequest<LogVolumeReport>(
      `/api/v1/projects/${projectId}/dashboard/log-volume?range=${range}&${filter}`,
    ),
  serviceSummary: (projectId: string, range: string) =>
    apiRequest<ServiceHealthSummary[]>(
      `/api/v1/projects/${projectId}/dashboard/service-summary?range=${range}`,
    ),
  responseMetrics: (projectId: string, range: string) =>
    apiRequest<ResponseMetricsSummary>(
      `/api/v1/projects/${projectId}/dashboard/response-metrics?range=${range}`,
    ),
  aiSummary: (projectId: string, range: string) =>
    apiRequest<AiDashboardSummary>(`/api/v1/projects/${projectId}/dashboard/ai-summary?range=${range}`),
};

export const adminApi = {
  listUsers: (page = 0, size = 20) =>
    apiRequest<PagedResponse<OpenApiSchemas['AdminUserSummaryResponse']>>(
      `/api/v1/admin/users?page=${page}&size=${size}`,
    ),
  replayOutboxEvent: (outboxEventId: string, reason: string) =>
    apiRequest<{
      outboxEventId: string;
      eventId: string;
      topic: string;
      status: string;
      skippedAlreadyProcessed: boolean;
      replayCount: number;
    }>(`/api/v1/admin/messaging/replay/${outboxEventId}`, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    }),
};
