import { BrowserRouter, Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider, useAuth } from '@/context/AuthContext';
import { ProjectProvider } from '@/context/ProjectContext';
import { ThemeProvider } from '@/context/ThemeContext';
import { AppShell } from '@/components/layout/AppShell';
import { ErrorBoundary } from '@/components/ui/ErrorBoundary';
import { appQueryClient } from '@/lib/queryClient';
import { LoginPage, RegisterPage } from '@/pages/AuthPages';
import { OnboardingPage } from '@/pages/OnboardingPage';
import { DashboardOverviewPage } from '@/pages/DashboardOverviewPage';
import { IncidentsListPage } from '@/pages/IncidentsListPage';
import { IncidentDetailPage } from '@/pages/IncidentDetailPage';
import { LogExplorerPage } from '@/pages/LogExplorerPage';
import { ServicesAndCredentialsPage } from '@/pages/ServicesAndCredentialsPage';
import { DetectionRulesPage } from '@/pages/DetectionRulesPage';
import { KnowledgeBasePage } from '@/pages/KnowledgeBasePage';
import { AnalyticsPage } from '@/pages/AnalyticsPage';
import { NotificationsPage } from '@/pages/NotificationsPage';
import { ProjectSettingsPage } from '@/pages/ProjectSettingsPage';
import { LoadingPanel } from '@/components/ui/DataState';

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
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />

      <Route element={<ProtectedRoute />}>
        <Route path="/onboarding" element={<OnboardingPage />} />
        <Route element={<AppShell />}>
          <Route path="/dashboard" element={<DashboardOverviewPage />} />
          <Route path="/incidents" element={<IncidentsListPage />} />
          <Route path="/incidents/:incidentId" element={<IncidentDetailPage />} />
          <Route path="/logs" element={<LogExplorerPage />} />
          <Route path="/services" element={<ServicesAndCredentialsPage />} />
          <Route path="/rules" element={<DetectionRulesPage />} />
          <Route path="/knowledge" element={<KnowledgeBasePage />} />
          <Route path="/analytics" element={<AnalyticsPage />} />
          <Route path="/notifications" element={<NotificationsPage />} />
          <Route path="/settings" element={<ProjectSettingsPage />} />
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <ErrorBoundary>
      <QueryClientProvider client={appQueryClient}>
        <ThemeProvider>
          <AuthProvider>
            <ProjectProvider>
              <BrowserRouter>
                <AppRoutes />
              </BrowserRouter>
            </ProjectProvider>
          </AuthProvider>
        </ThemeProvider>
      </QueryClientProvider>
    </ErrorBoundary>
  );
}
