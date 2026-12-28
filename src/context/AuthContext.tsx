import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { apiRequest, setCsrfToken } from '../services/api';
import type { UserProfile } from '../types/api';

interface AuthContextValue {
  user: UserProfile | null;
  loading: boolean;
  adminBootstrapAvailable: boolean | null;
  backendOffline: boolean;
  login: (email: string, password: string) => Promise<UserProfile>;
  register: (fullName: string, email: string, password: string, confirmPassword: string) => Promise<UserProfile>;
  bootstrapAdmin: (fullName: string, email: string, password: string, confirmPassword: string, setupToken: string) => Promise<UserProfile>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState(true);
  const [adminBootstrapAvailable, setAdminBootstrapAvailable] = useState<boolean | null>(null);
  const [backendOffline, setBackendOffline] = useState(false);

  const checkSession = useCallback(async () => {
    setLoading(true);
    try {
      const status = await apiRequest<{ adminBootstrapAvailable: boolean }>('/auth/status');
      setAdminBootstrapAvailable(status.adminBootstrapAvailable);
      setBackendOffline(false);
    } catch {
      setBackendOffline(true);
      setAdminBootstrapAvailable(null);
      setUser(null);
      setLoading(false);
      return;
    }

    try {
      const data = await apiRequest<{ user: UserProfile; csrfToken: string }>('/auth/me');
      setUser(data.user);
      setCsrfToken(data.csrfToken);
    } catch {
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void checkSession();
  }, [checkSession]);

  const login = async (email: string, password: string) => {
    const data = await apiRequest<{ user: UserProfile; csrfToken: string }>('/auth/login', {
      method: 'POST',
      body: { email, password },
      skipCsrf: true,
    });
    setCsrfToken(data.csrfToken);
    setUser(data.user);
    setBackendOffline(false);
    return data.user;
  };

  const register = async (fullName: string, email: string, password: string, confirmPassword: string) => {
    const data = await apiRequest<{ user: UserProfile; csrfToken: string }>('/auth/register', {
      method: 'POST',
      body: { fullName, email, password, confirmPassword },
      skipCsrf: true,
    });
    setCsrfToken(data.csrfToken);
    setUser(data.user);
    setBackendOffline(false);
    return data.user;
  };

  const bootstrapAdmin = async (fullName: string, email: string, password: string, confirmPassword: string, setupToken: string) => {
    const data = await apiRequest<{ user: UserProfile; csrfToken: string }>('/auth/bootstrap-admin', {
      method: 'POST',
      body: { fullName, email, password, confirmPassword, setupToken },
      skipCsrf: true,
    });
    setCsrfToken(data.csrfToken);
    setUser(data.user);
    setAdminBootstrapAvailable(false);
    setBackendOffline(false);
    return data.user;
  };

  const logout = async () => {
    try {
      await apiRequest('/auth/logout', { method: 'POST' });
    } finally {
      setCsrfToken(null);
      setUser(null);
    }
  };

  const refreshUser = async () => {
    const data = await apiRequest<{ user: UserProfile; csrfToken: string }>('/auth/me');
    setUser(data.user);
    setCsrfToken(data.csrfToken);
  };

  return (
    <AuthContext.Provider value={{
      user,
      loading,
      adminBootstrapAvailable,
      backendOffline,
      login,
      register,
      bootstrapAdmin,
      logout,
      refreshUser,
    }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
