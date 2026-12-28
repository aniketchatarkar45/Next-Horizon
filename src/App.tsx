import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';
import { ProtectedRoute } from './components/ProtectedRoute';

import { LandingPage } from './pages/LandingPage';
import { BootstrapAdminPage, ForgotPasswordPage, LoginPage, RegisterPage } from './pages/AuthPages';
import { DashboardPage } from './pages/DashboardPage';
import { ProfilePage } from './pages/ProfilePage';
import { RoleDetailPage, RolesExplorerPage } from './pages/RolesPages';
import { SkillsPage } from './pages/SkillsPage';
import { AssessmentsPage, InterviewBankPage } from './pages/AssessmentsPage';
import { GapAnalysisPage } from './pages/GapAnalysisPage';
import { RoadmapsPage } from './pages/RoadmapsPage';
import { ResourcesPage } from './pages/ResourcesPage';
import { EvidencePage } from './pages/EvidencePage';
import { RealityCheckPage } from './pages/RealityCheckPage';
import { JdExtractorPage } from './pages/JdExtractorPage';
import { ReadinessSimulatorPage } from './pages/ReadinessSimulatorPage';
import { DependencyMapPage } from './pages/DependencyMapPage';
import { ApplicationsPage } from './pages/ApplicationsPage';
import { ApplicationInsightsPage } from './pages/ApplicationInsightsPage';
import { ProgressAnalyticsPage } from './pages/ProgressAnalyticsPage';
import { AdminPage } from './pages/AdminPage';

const routerBasename = import.meta.env.BASE_URL && import.meta.env.BASE_URL !== '/'
  ? import.meta.env.BASE_URL.replace(/\/$/, '')
  : undefined;

export default function App() {
  return (
    <AuthProvider>
      <ToastProvider>
        <BrowserRouter basename={routerBasename}>
          <Routes>
            {/* Public routes */}
            <Route path="/" element={<LandingPage />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/setup-admin" element={<BootstrapAdminPage />} />
            <Route path="/roles" element={<RolesExplorerPage />} />
            <Route path="/roles/:roleId" element={<RoleDetailPage />} />
            <Route path="/resources" element={<ResourcesPage />} />
            <Route path="/interviews" element={<InterviewBankPage />} />

            {/* Authenticated user workspace routes (Modules 1–17) */}
            <Route path="/dashboard" element={<ProtectedRoute><DashboardPage /></ProtectedRoute>} />
            <Route path="/profile" element={<ProtectedRoute><ProfilePage /></ProtectedRoute>} />
            <Route path="/skills" element={<ProtectedRoute><SkillsPage /></ProtectedRoute>} />
            <Route path="/assessments" element={<ProtectedRoute><AssessmentsPage /></ProtectedRoute>} />
            <Route path="/gap-analysis" element={<ProtectedRoute><GapAnalysisPage /></ProtectedRoute>} />
            <Route path="/roadmaps" element={<ProtectedRoute><RoadmapsPage /></ProtectedRoute>} />
            <Route path="/evidence" element={<ProtectedRoute><EvidencePage /></ProtectedRoute>} />
            <Route path="/reality-check" element={<ProtectedRoute><RealityCheckPage /></ProtectedRoute>} />
            <Route path="/jd-extractor" element={<ProtectedRoute><JdExtractorPage /></ProtectedRoute>} />
            <Route path="/readiness" element={<ProtectedRoute><ReadinessSimulatorPage /></ProtectedRoute>} />
            <Route path="/dependencies" element={<ProtectedRoute><DependencyMapPage /></ProtectedRoute>} />
            <Route path="/applications" element={<ProtectedRoute><ApplicationsPage /></ProtectedRoute>} />
            <Route path="/application-insights" element={<ProtectedRoute><ApplicationInsightsPage /></ProtectedRoute>} />
            <Route path="/progress" element={<ProtectedRoute><ProgressAnalyticsPage /></ProtectedRoute>} />

            {/* Protected Admin Console (Module 18) */}
            <Route path="/admin" element={<ProtectedRoute requireAdmin><AdminPage /></ProtectedRoute>} />

            {/* Catch-all fallback */}
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
      </ToastProvider>
    </AuthProvider>
  );
}
