export type UUID = string;

export interface ProblemDetail {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  instance?: string;
  fieldErrors?: Record<string, string>;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface AuthTokens {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
}

export interface UserProfile {
  id: UUID;
  firstName: string;
  lastName: string;
  email: string;
  roles: string[];
  status: string;
  createdAt: string;
}

export type ProjectRole = 'OWNER' | 'MAINTAINER' | 'RESPONDER' | 'VIEWER';

export interface ProjectSummary {
  id: UUID;
  name: string;
  slug: string;
  description?: string;
  status: 'ACTIVE' | 'ARCHIVED';
  currentUserRole: ProjectRole;
  createdAt: string;
  updatedAt: string;
}

export interface ProjectMember {
  userId: UUID;
  firstName: string;
  lastName: string;
  email: string;
  role: ProjectRole;
  joinedAt: string;
}

export interface MonitoredService {
  id: UUID;
  projectId: UUID;
  name: string;
  slug: string;
  description?: string;
  environment: 'DEVELOPMENT' | 'STAGING' | 'PRODUCTION';
  technologyStack?: string;
  serviceVersion?: string;
  status: 'ACTIVE' | 'DISABLED' | 'ARCHIVED';
  createdAt: string;
  updatedAt: string;
}

export interface ServiceCredential {
  id: UUID;
  serviceId: UUID;
  name: string;
  keyPrefix: string;
  status: 'ACTIVE' | 'REVOKED' | 'EXPIRED';
  expiresAt: string;
  lastUsedAt?: string;
  createdAt: string;
  apiKey?: string;
}

export interface LogSummary {
  id: UUID;
  eventId: string;
  serviceId: UUID;
  serviceName: string;
  environment: string;
  level: 'TRACE' | 'DEBUG' | 'INFO' | 'WARN' | 'ERROR' | 'FATAL';
  message: string;
  traceId?: string;
  correlationId?: string;
  exceptionType?: string;
  occurredAt: string;
  ingestedAt: string;
}

export interface LogDetail extends LogSummary {
  loggerName?: string;
  threadName?: string;
  spanId?: string;
  stackTrace?: string;
  attributes: Record<string, unknown>;
  serviceVersion?: string;
}

export interface CursorPage<T> {
  items: T[];
  nextCursor?: string;
  hasMore: boolean;
}

export interface DetectionRule {
  id: UUID;
  projectId: UUID;
  serviceId?: UUID;
  serviceName?: string;
  name: string;
  description?: string;
  ruleType: string;
  status: 'ACTIVE' | 'DISABLED' | 'SUPPRESSED' | 'ARCHIVED';
  environment?: string;
  windowSeconds: number;
  minimumSamples: number;
  severity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  cooldownSeconds: number;
  revision: number;
  createdAt: string;
}

export interface Incident {
  id: UUID;
  reference: string;
  projectId: UUID;
  serviceId: UUID;
  serviceName: string;
  environment: string;
  title: string;
  description?: string;
  source: 'DETECTION' | 'MANUAL';
  status: 'OPEN' | 'ACKNOWLEDGED' | 'INVESTIGATING' | 'MITIGATED' | 'RESOLVED' | 'REOPENED' | 'MERGED';
  severity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  originalSeverity: string;
  assignedTo?: { userId: UUID; displayName: string; email: string } | null;
  investigationSummary?: string;
  suspectedCause?: string;
  mitigationSummary?: string;
  evidenceCount: number;
  firstObservedAt?: string;
  createdAt: string;
  acknowledgedAt?: string;
  resolvedAt?: string;
  lastActivityAt: string;
  reopenCount: number;
  version: number;
}

export interface IncidentTimelineEntry {
  id: UUID;
  eventType: string;
  actorDisplayName?: string;
  summary: string;
  occurredAt: string;
}

export interface IncidentComment {
  id: UUID;
  authorId: UUID;
  authorDisplayName?: string;
  commentType: string;
  content: string;
  redacted: boolean;
  createdAt: string;
  version: number;
}

export interface AnalysisHypothesis {
  hypothesisId: string;
  title: string;
  description: string;
  confidence: 'HIGH' | 'MEDIUM' | 'LOW';
  evidenceIds: string[];
  contradictingEvidenceIds: string[];
  historicalKnowledgeIds: string[];
  verificationSteps: string[];
  limitations: string[];
}

export interface AnalysisResult {
  analysisId: UUID;
  jobId: UUID;
  incidentId: UUID;
  status: string;
  analysisStatus: 'HYPOTHESES_AVAILABLE' | 'INSUFFICIENT_EVIDENCE';
  provider: string;
  model: string;
  promptVersion: string;
  contextTruncated: boolean;
  summary: string;
  observations: Array<{ description: string; evidenceIds: string[] }>;
  hypotheses: AnalysisHypothesis[];
  recommendations: Array<{ action: string; priority: string; evidenceIds: string[] }>;
  missingEvidence: string[];
  limitations: string[];
  relatedHistoricalIncidents: Array<{
    reference: string;
    title: string;
    relevanceReason: string;
    rootCauseStatus: string;
    citations: string[];
  }>;
  createdAt: string;
}

export interface AnalysisEvidence {
  evidenceIdentifier: string;
  evidenceType: string;
  sourceResourceId: string;
  sanitizedSummary: string;
  sourceTimestamp?: string;
}

export interface ProjectAiSettings {
  projectId: UUID;
  aiEnabled: boolean;
  autoAnalysisEnabled: boolean;
  eligibleSeverities: string[];
  preferredProvider: string;
  monthlyTokenBudget: number;
  maxJobsPerDay: number;
}

export interface KnowledgeDocument {
  id: UUID;
  projectId: UUID;
  serviceId?: UUID;
  environment?: string;
  title: string;
  description?: string;
  documentType: string;
  sourceType: string;
  category: string;
  sourceFilename?: string;
  status: 'PENDING' | 'INDEXING' | 'INDEXED' | 'FAILED' | 'STALE' | 'DELETED';
  verificationStatus: 'UNVERIFIED' | 'VERIFIED' | 'STALE' | 'REJECTED';
  createdAt: string;
  updatedAt: string;
  lastIndexedAt?: string;
  version: number;
}

export interface KnowledgeSearchResult {
  strategy: string;
  semanticHits: number;
  keywordHits: number;
  degraded: boolean;
  retrievalDurationMs: number;
  results: Array<{
    documentId: UUID;
    chunkId: UUID;
    revision: number;
    title: string;
    documentType: string;
    sourceType: string;
    section?: string;
    pageNumber?: number;
    rank: number;
    score: number;
    matchSource: string;
    excerpt: string;
    verificationStatus: string;
  }>;
}

export interface KnowledgeStatistics {
  totalDocuments: number;
  indexedDocuments: number;
  staleDocuments: number;
  pendingOrIndexingJobs: number;
  failedJobs: number;
  totalActiveChunks: number;
  totalRetrievalQueries: number;
  totalEmbeddingInputTokens: number;
}

export interface ProjectRagSettings {
  projectId: UUID;
  ragEnabled: boolean;
  autoIndexIncidents: boolean;
  defaultStrategy: 'SEMANTIC' | 'KEYWORD' | 'HYBRID';
  topK: number;
}

export interface NotificationItem {
  id: UUID;
  projectId: UUID;
  eventType: string;
  sourceEventId: UUID;
  resourceType: string;
  resourceId: UUID;
  incidentId?: UUID;
  severity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  title: string;
  summary: string;
  actionUrl: string;
  readStatus: 'UNREAD' | 'READ';
  readAt?: string;
  createdAt: string;
}

export interface NotificationPreference {
  id: UUID;
  userId: UUID;
  projectId?: UUID;
  enabledChannels: Array<'IN_APP' | 'EMAIL' | 'SLACK' | 'WEBHOOK'>;
  subscribedEventTypes: string[];
  minimumSeverity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  quietHoursEnabled: boolean;
  quietHoursStart?: string;
  quietHoursEnd?: string;
  timezoneId: string;
  criticalBypassQuietHours: boolean;
  updatedAt: string;
}

export interface NotificationIntegration {
  id: UUID;
  projectId: UUID;
  channelType: 'SLACK' | 'WEBHOOK';
  name: string;
  maskedTargetUrl: string;
  signingSecretConfigured: boolean;
  subscribedEventTypes: string[];
  minimumSeverity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  enabled: boolean;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface NotificationDeliveryItem {
  id: UUID;
  eventType: string;
  channelType: string;
  destinationMasked: string;
  subject: string;
  status: string;
  attemptCount: number;
  maxAttempts: number;
  lastErrorCode?: string;
  lastErrorSummary?: string;
  sentAt?: string;
  createdAt: string;
}

export interface DashboardOverview {
  projectId: UUID;
  range: string;
  periodStart: string;
  periodEnd: string;
  activeIncidents: number;
  criticalIncidents: number;
  highIncidents: number;
  resolvedInPeriod: number;
  activeServices: number;
  totalLogsInPeriod: number;
  errorLogsInPeriod: number;
  errorRatePercent: number;
  aiAnalysesCompleted: number;
  knowledgeDocumentsIndexed: number;
  meanTimeToAcknowledgeSeconds?: number;
  meanTimeToResolveSeconds?: number;
  recentUnreadNotifications: number;
}

export interface IncidentTrendsReport {
  projectId: UUID;
  range: string;
  series: Array<{
    bucketStart: string;
    totalCreated: number;
    criticalCount: number;
    highCount: number;
    resolvedCount: number;
  }>;
}

export interface LogVolumeReport {
  projectId: UUID;
  range: string;
  series: Array<{
    bucketStart: string;
    totalLogs: number;
    errorLogs: number;
    warnLogs: number;
    fatalLogs: number;
  }>;
}

export interface ServiceHealthSummary {
  serviceId: UUID;
  serviceName: string;
  environment: string;
  status: string;
  activeIncidents: number;
  totalLogsInPeriod: number;
  errorLogsInPeriod: number;
  errorRatePercent: number;
}

export interface ResponseMetricsSummary {
  projectId: UUID;
  range: string;
  totalIncidents: number;
  activeIncidents: number;
  resolvedIncidents: number;
  reopenedIncidents: number;
  unassignedIncidents: number;
  mttdSeconds?: number;
  mttaSeconds?: number;
  mttrSeconds?: number;
  mttmSeconds?: number;
  recurrenceRatePercent?: number;
  incidentsBySeverity: Record<string, number>;
  incidentsByEnvironment: Record<string, number>;
  acknowledgedUnder5m: number;
  acknowledged5mTo15m: number;
  acknowledgedOver15m: number;
  resolvedUnder30m: number;
  resolved30mTo2h: number;
  resolvedOver2h: number;
}

export interface AiDashboardSummary {
  projectId: UUID;
  range: string;
  totalJobs: number;
  completedJobs: number;
  failedJobs: number;
  totalTokens: number;
  estimatedCostUsd: number;
  helpfulFeedbackCount: number;
  incorrectFeedbackCount: number;
  knowledgeDocumentsIndexed: number;
  knowledgeDocumentsStale: number;
  knowledgeChunksTotal: number;
  retrievalCitationsCount: number;
}
