import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { EmptyState, LoadingState } from './StateViews';

export function ProtectedRoute({ children, requireAdmin = false }: { children: ReactNode; requireAdmin?: boolean }) {
  const { user, loading, backendOffline } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <div className="container py-5">
        <LoadingState rows={5} label="Verifying active session..." />
      </div>
    );
  }

  if (backendOffline) {
    return (
      <div className="container py-5">
        <EmptyState
          title="Java Servlet Backend Required"
          description="This workspace communicates directly with Next Horizon's Java 25 Servlet 4.0 APIs on Apache Tomcat 9 backed by Oracle AI Database 26ai Free. Deploy the Maven WAR and start Oracle to sign in and use all 18 live modules."
        />
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  if (requireAdmin && user.role !== 'ADMIN') {
    return (
      <div className="container py-5">
        <EmptyState
          title="Administrator Access Required"
          description="This section is restricted to verified ADMIN accounts."
        />
      </div>
    );
  }

  return <>{children}</>;
}
