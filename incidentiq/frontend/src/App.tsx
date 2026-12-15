import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider, useAuth } from '@/context/AuthContext';
import { ProjectProvider } from '@/context/ProjectContext';
import { ThemeProvider } from '@/context/ThemeContext';
import { ToastProvider } from '@/app/providers/ToastContext';
import { LegacyProjectRedirect, ProjectScopeGuard } from '@/app/ProjectScopeGuard';
import { AppShell } from '@/components/layout/AppShell';
import { ErrorBoundary } from '@/components/ui/ErrorBoundary';
import { LoadingPanel } from '@/components/ui/DataState';
import { appQueryClient } from '@/lib/queryClient';
import { LoginPage, RegisterPage } from '@/pages/AuthPages';
import { ForbiddenPage, NotFoundPage } from '@/features/auth/ErrorPages';

export { NotFoundPage, ForbiddenPage };

const OnboardingPage = lazy(() =>
  import('@/pages/OnboardingPage').then((m) => ({ default: m.OnboardingPage })),
);
const LandingPage = lazy(() =>
  import('@/features/public/LandingPage').then((m) => ({ default: m.LandingPage })),
);
const DemoWorkspacePage = lazy(() =>
  import('@/features/demo/DemoWorkspacePage').then((m) => ({ default: m.DemoWorkspacePage })),
);
const DocsPortalPage = lazy(() =>
  import('@/features/docs/DocsPortalPage').then((m) => ({ default: m.DocsPortalPage })),
);
const DashboardOverviewPage = lazy(() =>
  import('@/pages/DashboardOverviewPage').then((m) => ({ default: m.DashboardOverviewPage })),
);
const IncidentsListPage = lazy(() =>
  import('@/pages/IncidentsListPage').then((m) => ({ default: m.IncidentsListPage })),
);
const IncidentDetailPage = lazy(() =>
  import('@/pages/IncidentDetailPage').then((m) => ({ default: m.IncidentDetailPage })),
);
const LogExplorerPage = lazy(() =>
  import('@/pages/LogExplorerPage').then((m) => ({ default: m.LogExplorerPage })),
);
const ServicesAndCredentialsPage = lazy(() =>
  import('@/pages/ServicesAndCredentialsPage').then((m) => ({ default: m.ServicesAndCredentialsPage })),
);
const ServiceDetailPage = lazy(() =>
  import('@/pages/ServiceDetailPage').then((m) => ({ default: m.ServiceDetailPage })),
);
const DetectionRulesPage = lazy(() =>
  import('@/pages/DetectionRulesPage').then((m) => ({ default: m.DetectionRulesPage })),
);
const AiInvestigationsPage = lazy(() =>
  import('@/features/analysis/AiInvestigationsPage').then((m) => ({ default: m.AiInvestigationsPage })),
);
const KnowledgeBasePage = lazy(() =>
  import('@/pages/KnowledgeBasePage').then((m) => ({ default: m.KnowledgeBasePage })),
);
const KnowledgeDocumentDetailPage = lazy(() =>
  import('@/features/knowledge/KnowledgeDocumentDetailPage').then((m) => ({
    default: m.KnowledgeDocumentDetailPage,
  })),
);
const AnalyticsPage = lazy(() =>
  import('@/pages/AnalyticsPage').then((m) => ({ default: m.AnalyticsPage })),
);
const NotificationsPage = lazy(() =>
  import('@/pages/NotificationsPage').then((m) => ({ default: m.NotificationsPage })),
);
const ProjectSettingsPage = lazy(() =>
  import('@/pages/ProjectSettingsPage').then((m) => ({ default: m.ProjectSettingsPage })),
);
const ProjectsDirectoryPage = lazy(() =>
  import('@/features/projects/ProjectsDirectoryPage').then((m) => ({
    default: m.ProjectsDirectoryPage,
  })),
);
const UserAccountSettingsPage = lazy(() =>
  import('@/features/settings/UserAccountSettingsPage').then((m) => ({
    default: m.UserAccountSettingsPage,
  })),
);

function ProtectedRoute() {
  const { isAuthenticated, isLoading } = useAuth();
  if (isLoading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-canvas">
        <LoadingPanel label="Verifying session..." />
      </div>
    );
  }
  return isAuthenticated ? <Outlet /> : <Navigate to="/login" replace />;
}

export function AppRoutes() {
  return (
    <Suspense fallback={<LoadingPanel label="Opening workspace..." />}>
      <Routes>
        <Route path="/" element={<LandingPage />} />
        <Route path="/demo" element={<DemoWorkspacePage />} />
        <Route path="/docs" element={<DocsPortalPage />} />
        <Route path="/docs/:topic" element={<DocsPortalPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />

        <Route element={<ProtectedRoute />}>
          <Route path="/onboarding" element={<OnboardingPage />} />

          <Route element={<AppShell />}>
            {/* Workspace & Account Routes */}
            <Route path="/projects" element={<ProjectsDirectoryPage />} />
            <Route path="/notifications" element={<NotificationsPage />} />
            <Route path="/settings/profile" element={<UserAccountSettingsPage />} />
            <Route path="/settings/security" element={<UserAccountSettingsPage />} />
            <Route path="/settings/notifications" element={<NotificationsPage />} />
            <Route path="/forbidden" element={<ForbiddenPage />} />

            {/* Canonical Project-Scoped Routes */}
            <Route path="/projects/:projectId" element={<ProjectScopeGuard />}>
              <Route index element={<Navigate to="overview" replace />} />
              <Route path="overview" element={<DashboardOverviewPage />} />
              <Route path="incidents" element={<IncidentsListPage />} />
              <Route path="incidents/:incidentId" element={<IncidentDetailPage />} />
              <Route path="logs" element={<LogExplorerPage />} />
              <Route path="services" element={<ServicesAndCredentialsPage />} />
              <Route path="services/:serviceId" element={<ServiceDetailPage />} />
              <Route path="detection-rules" element={<DetectionRulesPage />} />
              <Route path="analyses" element={<AiInvestigationsPage />} />
              <Route path="knowledge" element={<KnowledgeBasePage />} />
              <Route path="knowledge/:documentId" element={<KnowledgeDocumentDetailPage />} />
              <Route path="analytics" element={<AnalyticsPage />} />
              <Route path="settings" element={<ProjectSettingsPage />} />
              <Route path="settings/members" element={<ProjectSettingsPage initialTab="members" />} />
              <Route element={<ProjectScopeGuard requiresManage />}>
                <Route path="integrations" element={<NotificationsPage key="integrations" integrations />} />
              </Route>
              <Route path="*" element={<NotFoundPage />} />
            </Route>

            {/* Backward-Compatible Legacy Aliases */}
            <Route path="/dashboard" element={<LegacyProjectRedirect section="overview" />} />
            <Route path="/incidents" element={<LegacyProjectRedirect section="incidents" />} />
            <Route
              path="/incidents/:incidentId"
              element={<LegacyProjectRedirect section="incidents" paramKey="incidentId" />}
            />
            <Route path="/logs" element={<LegacyProjectRedirect section="logs" />} />
            <Route path="/services" element={<LegacyProjectRedirect section="services" />} />
            <Route
              path="/services/:serviceId"
              element={<LegacyProjectRedirect section="services" paramKey="serviceId" />}
            />
            <Route path="/rules" element={<LegacyProjectRedirect section="detection-rules" />} />
            <Route path="/analyses" element={<LegacyProjectRedirect section="analyses" />} />
            <Route path="/knowledge" element={<LegacyProjectRedirect section="knowledge" />} />
            <Route path="/analytics" element={<LegacyProjectRedirect section="analytics" />} />
            <Route path="/integrations" element={<LegacyProjectRedirect section="integrations" />} />
            <Route path="/settings" element={<LegacyProjectRedirect section="settings" />} />
            <Route path="/profile" element={<Navigate to="/settings/profile" replace />} />
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>

        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  );
}

export default function App() {
  return (
    <ErrorBoundary>
      <QueryClientProvider client={appQueryClient}>
        <ThemeProvider>
          <ToastProvider>
            <AuthProvider>
              <ProjectProvider>
                <BrowserRouter>
                  <AppRoutes />
                </BrowserRouter>
              </ProjectProvider>
            </AuthProvider>
          </ToastProvider>
        </ThemeProvider>
      </QueryClientProvider>
    </ErrorBoundary>
  );
}
