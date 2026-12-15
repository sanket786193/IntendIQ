# Integration inventory

OpenAPI snapshot. O owner, M maintainer or owner, R responder or higher, V any member. Roles are UI policy estimates. Server checks prevail. Request and response names refer to [the exported schemas](../api/openapi.json). Query names follow the body type. A dash indicates no schema. VERIFIED_COMPLETE is limited to a successful operation in the synthetic workflow, not all permissions and edge cases. NOT_IMPLEMENTED means no direct UI call. Public auth endpoints still require valid inputs.

Module | Method | Path | Auth | Role | Body and query | Response | Screen | Status
---|---|---|---|---|---|---|---|---
notification-controller | GET | /api/v1/users/me/notification-preferences | JWT | N/A | - | PreferenceResponse | Notifications | IMPLEMENTED_UNVERIFIED
notification-controller | PUT | /api/v1/users/me/notification-preferences | JWT | N/A | UpdatePreferenceRequest | PreferenceResponse | Notifications | IMPLEMENTED_UNVERIFIED
project-notification-controller | GET | /api/v1/projects/{projectId}/notification-preferences | JWT | V | - | PreferenceResponse | Notifications | IMPLEMENTED_UNVERIFIED
project-notification-controller | PUT | /api/v1/projects/{projectId}/notification-preferences | JWT | V | UpdatePreferenceRequest | PreferenceResponse | Notifications | IMPLEMENTED_UNVERIFIED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/settings | JWT | M | - | ProjectRagSettingsResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | PUT | /api/v1/projects/{projectId}/knowledge/settings | JWT | M | UpdateProjectRagSettingsRequest | ProjectRagSettingsResponse | knowledge | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/postmortem | JWT | V | - | IncidentPostmortemResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | PUT | /api/v1/projects/{projectId}/incidents/{incidentId}/postmortem | JWT | R | SavePostmortemRequest | IncidentPostmortemResponse | incidents | IMPLEMENTED_UNVERIFIED
project-ai-controller | GET | /api/v1/projects/{projectId}/ai/settings | JWT | M | - | ProjectAiSettingsResponse | Settings | IMPLEMENTED_UNVERIFIED
project-ai-controller | PUT | /api/v1/projects/{projectId}/ai/settings | JWT | M | UpdateProjectAiSettingsRequest | ProjectAiSettingsResponse | Settings | IMPLEMENTED_UNVERIFIED
project-controller | GET | /api/v1/projects | JWT | N/A | status search page size sortBy sortDirection | PagedResponseProjectResponse | projects | VERIFIED_COMPLETE
project-controller | POST | /api/v1/projects | JWT | N/A | CreateProjectRequest | ProjectResponse | projects | VERIFIED_COMPLETE
project-membership-controller | POST | /api/v1/projects/{projectId}/transfer-ownership | JWT | O | TransferProjectOwnershipRequest | - | transfer-ownership | IMPLEMENTED_UNVERIFIED
service-controller | GET | /api/v1/projects/{projectId}/services | JWT | V | environment status search page size sortBy sortDirection | PagedResponseServiceResponse | services | VERIFIED_COMPLETE
service-controller | POST | /api/v1/projects/{projectId}/services | JWT | M | RegisterServiceRequest | ServiceResponse | services | VERIFIED_COMPLETE
service-controller | POST | /api/v1/projects/{projectId}/services/{serviceId}/enable | JWT | M | - | ServiceResponse | services | IMPLEMENTED_UNVERIFIED
service-controller | POST | /api/v1/projects/{projectId}/services/{serviceId}/disable | JWT | M | - | ServiceResponse | services | IMPLEMENTED_UNVERIFIED
service-credential-controller | GET | /api/v1/projects/{projectId}/services/{serviceId}/credentials | JWT | M | - | ServiceCredentialSummaryResponse[] | services | VERIFIED_COMPLETE
service-credential-controller | POST | /api/v1/projects/{projectId}/services/{serviceId}/credentials | JWT | M | CreateServiceCredentialRequest | GeneratedServiceCredentialResponse | services | VERIFIED_COMPLETE
service-credential-controller | POST | /api/v1/projects/{projectId}/services/{serviceId}/credentials/{credentialId}/rotate | JWT | M | RotateServiceCredentialRequest | GeneratedServiceCredentialResponse | services | VERIFIED_COMPLETE
service-credential-controller | POST | /api/v1/projects/{projectId}/services/{serviceId}/credentials/{credentialId}/revoke | JWT | M | - | - | services | VERIFIED_COMPLETE
service-controller | POST | /api/v1/projects/{projectId}/services/{serviceId}/archive | JWT | M | - | ServiceResponse | services | IMPLEMENTED_UNVERIFIED
project-controller | POST | /api/v1/projects/{projectId}/restore | JWT | O | - | ProjectResponse | restore | IMPLEMENTED_UNVERIFIED
project-notification-controller | GET | /api/v1/projects/{projectId}/notifications/integrations | JWT | M | - | IntegrationResponse[] | Integrations | IMPLEMENTED_UNVERIFIED
project-notification-controller | POST | /api/v1/projects/{projectId}/notifications/integrations | JWT | M | CreateIntegrationRequest | IntegrationResponse | Integrations | IMPLEMENTED_UNVERIFIED
project-notification-controller | POST | /api/v1/projects/{projectId}/notifications/deliveries/{deliveryId}/retry | JWT | M | - | DeliveryResponse | Integrations | IMPLEMENTED_UNVERIFIED
project-membership-controller | GET | /api/v1/projects/{projectId}/members | JWT | V | - | ProjectMemberResponse[] | Settings | VERIFIED_COMPLETE
project-membership-controller | POST | /api/v1/projects/{projectId}/members | JWT | O | AddProjectMemberRequest | ProjectMemberResponse | Settings | VERIFIED_COMPLETE
knowledge-controller | POST | /api/v1/projects/{projectId}/knowledge/search | JWT | V | SearchKnowledgeRequest | KnowledgeSearchApiResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | POST | /api/v1/projects/{projectId}/knowledge/indexing-jobs/{jobId}/retry | JWT | M | - | IndexingJobResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | POST | /api/v1/projects/{projectId}/knowledge/indexing-jobs/{jobId}/cancel | JWT | M | reason | IndexingJobResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/documents | JWT | V | documentType status page size | PagedResponseKnowledgeDocumentResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | POST | /api/v1/projects/{projectId}/knowledge/documents | JWT | R | CreateKnowledgeDocumentRequest | KnowledgeDocumentIngestionResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | POST | /api/v1/projects/{projectId}/knowledge/documents/{documentId}/verify | JWT | M | status | KnowledgeDocumentResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | POST | /api/v1/projects/{projectId}/knowledge/documents/{documentId}/reindex | JWT | M | - | KnowledgeDocumentIngestionResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | POST | /api/v1/projects/{projectId}/knowledge/documents/upload | JWT | R | multipart file title description documentType category serviceId environment | KnowledgeDocumentIngestionResponse | knowledge | IMPLEMENTED_UNVERIFIED
incident-controller | GET | /api/v1/projects/{projectId}/incidents | JWT | V | status severity serviceId environment assignedTo unassignedOnly source detectionRuleId createdFrom createdTo resolvedFrom resolvedTo reference keyword reopenedOnly sortBy sortDirection cursor page limit | IncidentPageResponse | incidents | VERIFIED_COMPLETE
incident-controller | POST | /api/v1/projects/{projectId}/incidents | JWT | R | CreateManualIncidentRequest | IncidentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/unassign | JWT | M or R self | UnassignIncidentRequest | IncidentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/severity | JWT | R | ChangeSeverityRequest | IncidentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/resolve | JWT | R | ResolveIncidentRequest | IncidentResponse | incidents | VERIFIED_COMPLETE
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/reopen | JWT | R | ReopenIncidentRequest | IncidentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/relationships | JWT | V | - | IncidentRelationshipResponse[] | Incident Detail | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/relationships | JWT | R | LinkIncidentRequest | IncidentRelationshipResponse | No direct screen | NOT_IMPLEMENTED
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/mitigate | JWT | R | MitigateIncidentRequest | IncidentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/merge | JWT | M | MergeIncidentRequest | IncidentResponse | Incident Detail | IMPLEMENTED_UNVERIFIED
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/investigate | JWT | R | StartInvestigationRequest | IncidentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/evidence | JWT | V | page size | IncidentEvidenceResponse[] | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/evidence | JWT | R | AttachEvidenceRequest | IncidentEvidenceResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/comments | JWT | V | page size | PagedResponseIncidentCommentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/comments | JWT | R | AddCommentRequest | IncidentCommentResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/assign | JWT | M or R self | AssignIncidentRequest | IncidentResponse | incidents | IMPLEMENTED_UNVERIFIED
analysis-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses | JWT | V | page size | PagedResponseAnalysisResultResponse | AI | IMPLEMENTED_UNVERIFIED
analysis-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses | JWT | R | RequestInvestigationRequest | InvestigationJobResponse | AI | IMPLEMENTED_UNVERIFIED
analysis-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}/feedback | JWT | V | - | AnalysisFeedbackResponse[] | No direct screen | NOT_IMPLEMENTED
analysis-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}/feedback | JWT | R | SubmitFeedbackRequest | AnalysisFeedbackResponse | AI | IMPLEMENTED_UNVERIFIED
analysis-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/jobs/{jobId}/retry | JWT | R | - | InvestigationJobResponse | AI | IMPLEMENTED_UNVERIFIED
analysis-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/jobs/{jobId}/cancel | JWT | R | CancelInvestigationRequest | InvestigationJobResponse | AI | IMPLEMENTED_UNVERIFIED
incident-controller | POST | /api/v1/projects/{projectId}/incidents/{incidentId}/acknowledge | JWT | R | ExpectedVersionRequest | IncidentResponse | incidents | VERIFIED_COMPLETE
detection-rule-controller | GET | /api/v1/projects/{projectId}/detection-rules | JWT | V | type status page size | PagedResponseDetectionRuleResponse | detection-rules | VERIFIED_COMPLETE
detection-rule-controller | POST | /api/v1/projects/{projectId}/detection-rules | JWT | M | CreateDetectionRuleRequest | DetectionRuleResponse | detection-rules | VERIFIED_COMPLETE
detection-rule-controller | POST | /api/v1/projects/{projectId}/detection-rules/{ruleId}/suppress | JWT | M | SuppressDetectionRuleRequest | DetectionRuleResponse | detection-rules | IMPLEMENTED_UNVERIFIED
detection-rule-controller | POST | /api/v1/projects/{projectId}/detection-rules/{ruleId}/simulate | JWT | M | SimulateDetectionRuleRequest | RuleSimulationResponse | detection-rules | IMPLEMENTED_UNVERIFIED
detection-rule-controller | POST | /api/v1/projects/{projectId}/detection-rules/{ruleId}/enable | JWT | M | - | DetectionRuleResponse | detection-rules | IMPLEMENTED_UNVERIFIED
detection-rule-controller | POST | /api/v1/projects/{projectId}/detection-rules/{ruleId}/disable | JWT | M | - | DetectionRuleResponse | detection-rules | IMPLEMENTED_UNVERIFIED
detection-rule-controller | POST | /api/v1/projects/{projectId}/detection-rules/{ruleId}/archive | JWT | M | - | DetectionRuleResponse | detection-rules | IMPLEMENTED_UNVERIFIED
detection-rule-controller | POST | /api/v1/projects/{projectId}/detection-rules/defaults | JWT | M | - | DetectionRuleResponse[] | detection-rules | VERIFIED_COMPLETE
project-controller | POST | /api/v1/projects/{projectId}/archive | JWT | O | - | ProjectResponse | archive | IMPLEMENTED_UNVERIFIED
notification-controller | POST | /api/v1/notifications/{notificationId}/read | JWT | N/A | - | NotificationResponse | notifications | VERIFIED_COMPLETE
notification-controller | POST | /api/v1/notifications/read-all | JWT | N/A | projectId | object | notifications | IMPLEMENTED_UNVERIFIED
log-ingestion-controller | POST | /api/v1/logs/ingest | service key | N/A | IngestLogRequest | IngestLogResponse | logs | VERIFIED_COMPLETE
log-ingestion-controller | POST | /api/v1/logs/ingest/batch | service key | N/A | IngestBatchLogsRequest | IngestBatchLogsResponse | No direct screen | NOT_IMPLEMENTED
auth-controller | POST | /api/v1/auth/register | public | N/A | RegisterRequest | RegisterResponse | auth | VERIFIED_COMPLETE
auth-controller | POST | /api/v1/auth/refresh | refresh token | N/A | RefreshTokenRequest | AuthTokensResponse | auth | VERIFIED_COMPLETE
auth-controller | POST | /api/v1/auth/logout | refresh token | N/A | LogoutRequest | - | auth | VERIFIED_COMPLETE
auth-controller | POST | /api/v1/auth/login | public | N/A | LoginRequest | AuthTokensResponse | auth | VERIFIED_COMPLETE
auth-controller | POST | /api/v1/auth/change-password | JWT | N/A | ChangePasswordRequest | - | Profile | IMPLEMENTED_UNVERIFIED
admin-event-replay-controller | POST | /api/v1/admin/messaging/replay/{outboxEventId} | JWT | admin | ReplayEventRequest | ReplayEventResponse | No direct screen | NOT_IMPLEMENTED
project-controller | GET | /api/v1/projects/{projectId} | JWT | V | - | ProjectResponse | No direct screen | NOT_IMPLEMENTED
project-controller | PATCH | /api/v1/projects/{projectId} | JWT | M | UpdateProjectRequest | ProjectResponse | projects | IMPLEMENTED_UNVERIFIED
service-controller | GET | /api/v1/projects/{projectId}/services/{serviceId} | JWT | V | - | ServiceResponse | Service Detail | IMPLEMENTED_UNVERIFIED
service-controller | PATCH | /api/v1/projects/{projectId}/services/{serviceId} | JWT | M | UpdateServiceRequest | ServiceResponse | services | IMPLEMENTED_UNVERIFIED
project-notification-controller | DELETE | /api/v1/projects/{projectId}/notifications/integrations/{integrationId} | JWT | M | - | - | Integrations | IMPLEMENTED_UNVERIFIED
project-notification-controller | PATCH | /api/v1/projects/{projectId}/notifications/integrations/{integrationId} | JWT | M | UpdateIntegrationRequest | IntegrationResponse | Integrations | IMPLEMENTED_UNVERIFIED
project-membership-controller | DELETE | /api/v1/projects/{projectId}/members/{userId} | JWT | O | - | - | Settings | IMPLEMENTED_UNVERIFIED
project-membership-controller | PATCH | /api/v1/projects/{projectId}/members/{userId} | JWT | O | UpdateProjectMemberRoleRequest | ProjectMemberResponse | Settings | IMPLEMENTED_UNVERIFIED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/documents/{documentId} | JWT | V | - | KnowledgeDocumentResponse | Knowledge Document Detail | IMPLEMENTED_UNVERIFIED
knowledge-controller | DELETE | /api/v1/projects/{projectId}/knowledge/documents/{documentId} | JWT | M | reason | - | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | PATCH | /api/v1/projects/{projectId}/knowledge/documents/{documentId} | JWT | R | UpdateKnowledgeDocumentRequest | KnowledgeDocumentResponse | No direct screen | NOT_IMPLEMENTED
incident-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId} | JWT | V | - | IncidentResponse | incidents | VERIFIED_COMPLETE
incident-controller | PATCH | /api/v1/projects/{projectId}/incidents/{incidentId} | JWT | R | UpdateIncidentDetailsRequest | IncidentResponse | No direct screen | NOT_IMPLEMENTED
incident-collaboration-controller | DELETE | /api/v1/projects/{projectId}/incidents/{incidentId}/comments/{commentId} | JWT | R | - | IncidentCommentResponse | Incident Detail | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | PATCH | /api/v1/projects/{projectId}/incidents/{incidentId}/comments/{commentId} | JWT | R | EditCommentRequest | IncidentCommentResponse | Incident Detail | IMPLEMENTED_UNVERIFIED
detection-rule-controller | GET | /api/v1/projects/{projectId}/detection-rules/{ruleId} | JWT | V | - | DetectionRuleResponse | No direct screen | NOT_IMPLEMENTED
detection-rule-controller | PATCH | /api/v1/projects/{projectId}/detection-rules/{ruleId} | JWT | M | UpdateDetectionRuleRequest | DetectionRuleResponse | detection-rules | IMPLEMENTED_UNVERIFIED
user-profile-controller | GET | /api/v1/users/me | JWT | N/A | - | UserProfileResponse | Profile | VERIFIED_COMPLETE
log-query-controller | GET | /api/v1/projects/{projectId}/services/{serviceId}/logs | JWT | V | level environment startTime endTime traceId correlationId messageKeyword cursor limit | LogCursorPageResponseLogSummaryResponse | Service Detail (Logs tab) | IMPLEMENTED_UNVERIFIED
project-notification-controller | GET | /api/v1/projects/{projectId}/notifications/deliveries | JWT | M | page size | PagedResponseDeliveryResponse | Integrations | IMPLEMENTED_UNVERIFIED
project-notification-controller | GET | /api/v1/projects/{projectId}/notifications/deliveries/{deliveryId} | JWT | M | - | DeliveryDetailsResponse | Integrations | IMPLEMENTED_UNVERIFIED
log-query-controller | GET | /api/v1/projects/{projectId}/logs | JWT | V | serviceId level environment startTime endTime traceId correlationId messageKeyword cursor limit | LogCursorPageResponseLogSummaryResponse | logs | VERIFIED_COMPLETE
log-query-controller | GET | /api/v1/projects/{projectId}/logs/{logId} | JWT | V | - | LogDetailResponse | logs | IMPLEMENTED_UNVERIFIED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/statistics | JWT | V | - | KnowledgeStatisticsResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/indexing-jobs | JWT | V | documentId page size | PagedResponseIndexingJobResponse | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/indexing-jobs/{jobId} | JWT | V | - | IndexingJobResponse | No direct screen | NOT_IMPLEMENTED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/documents/{documentId}/versions | JWT | V | - | KnowledgeDocumentVersionResponse[] | knowledge | IMPLEMENTED_UNVERIFIED
knowledge-controller | GET | /api/v1/projects/{projectId}/knowledge/documents/{documentId}/chunks | JWT | V | page size | PagedResponseKnowledgeChunkResponse | knowledge | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/timeline | JWT | V | cursor page size | IncidentTimelineResponse | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/resolutions | JWT | V | - | IncidentResolutionResponse[] | incidents | IMPLEMENTED_UNVERIFIED
incident-collaboration-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/assignments | JWT | V | - | IncidentAssignmentResponse[] | No direct screen | NOT_IMPLEMENTED
analysis-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId} | JWT | V | - | AnalysisResultResponse | No direct screen | NOT_IMPLEMENTED
analysis-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}/evidence | JWT | V | - | AnalysisEvidenceResponse[] | AI | IMPLEMENTED_UNVERIFIED
analysis-controller | GET | /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/jobs/{jobId} | JWT | V | - | InvestigationJobResponse | AI | IMPLEMENTED_UNVERIFIED
incident-controller | GET | /api/v1/projects/{projectId}/incidents/statistics | JWT | V | from to | IncidentStatisticsResponse | Analytics | IMPLEMENTED_UNVERIFIED
project-events-stream-controller | GET | /api/v1/projects/{projectId}/events/stream | JWT | V | - | SseEmitter | Shell | VERIFIED_COMPLETE
detection-history-controller | GET | /api/v1/projects/{projectId}/detections | JWT | V | serviceId environment severity ruleId state fingerprint startTime endTime page size | PagedResponseDetectionCandidateResponse | Detection Episodes tab | IMPLEMENTED_UNVERIFIED
detection-history-controller | GET | /api/v1/projects/{projectId}/detections/{candidateId} | JWT | V | - | DetectionCandidateResponse | No direct screen | NOT_IMPLEMENTED
detection-history-controller | GET | /api/v1/projects/{projectId}/detections/{candidateId}/evidence | JWT | V | - | DetectionEvidenceResponse[] | Detection Episodes tab | IMPLEMENTED_UNVERIFIED
dashboard-controller | GET | /api/v1/projects/{projectId}/dashboard/service-summary | JWT | V | range | ServiceHealthSummary[] | dashboard | IMPLEMENTED_UNVERIFIED
dashboard-controller | GET | /api/v1/projects/{projectId}/dashboard/response-metrics | JWT | V | range | ResponseMetricsSummary | Analytics | IMPLEMENTED_UNVERIFIED
dashboard-controller | GET | /api/v1/projects/{projectId}/dashboard/overview | JWT | M | range | DashboardOverview | dashboard | VERIFIED_COMPLETE
dashboard-controller | GET | /api/v1/projects/{projectId}/dashboard/log-volume | JWT | V | range serviceId environment | LogVolumeReport | dashboard | IMPLEMENTED_UNVERIFIED
dashboard-controller | GET | /api/v1/projects/{projectId}/dashboard/incident-trends | JWT | V | range serviceId environment | IncidentTrendsReport | dashboard | IMPLEMENTED_UNVERIFIED
dashboard-controller | GET | /api/v1/projects/{projectId}/dashboard/ai-summary | JWT | M | range | AiDashboardSummary | Analytics | IMPLEMENTED_UNVERIFIED
project-controller | GET | /api/v1/projects/{projectId}/audit-logs | JWT | V | page size | PagedResponseProjectAuditLogResponse | Settings | IMPLEMENTED_UNVERIFIED
project-ai-controller | GET | /api/v1/projects/{projectId}/ai/usage | JWT | M | from to | ProjectAiUsageResponse | AI Investigations | IMPLEMENTED_UNVERIFIED
notification-controller | GET | /api/v1/notifications | JWT | N/A | projectId status page size | PagedResponseNotificationResponse | notifications | VERIFIED_COMPLETE
notification-controller | GET | /api/v1/notifications/unread-count | JWT | N/A | projectId | UnreadCountResponse | notifications | IMPLEMENTED_UNVERIFIED
admin-user-controller | GET | /api/v1/admin/users | JWT | admin | page size | PagedResponseAdminUserSummaryResponse | No direct screen | NOT_IMPLEMENTED
