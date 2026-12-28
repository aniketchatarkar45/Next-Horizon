import type { ApiResponse } from '../types/api';

/**
 * Centralized Fetch API client talking directly to Java Servlet 4.0 REST endpoints.
 * ZERO mock data, ZERO fake fallbacks, ZERO localStorage database persistence.
 */
const DEFAULT_API_BASE = `${import.meta.env.BASE_URL || '/'}api`;
const API_BASE = (import.meta.env.VITE_API_BASE_URL || DEFAULT_API_BASE).replace(/\/$/, '');

let inMemoryCsrfToken = '';

export function setCsrfToken(token: string | null | undefined): void {
  inMemoryCsrfToken = token || '';
}

export class ApiError extends Error {
  status: number;
  errors: Record<string, string> | string | null;
  isBackendUnavailable: boolean;

  constructor(status: number, message: string, errors: Record<string, string> | string | null = null, isBackendUnavailable = false) {
    super(message);
    this.status = status;
    this.errors = errors;
    this.isBackendUnavailable = isBackendUnavailable;
  }
}

async function ensureCsrfToken(): Promise<string> {
  if (inMemoryCsrfToken) return inMemoryCsrfToken;
  try {
    const res = await fetch(`${API_BASE}/auth/csrf`, { credentials: 'include' });
    const ct = res.headers.get('content-type') || '';
    if (res.ok && ct.includes('application/json')) {
      const json = (await res.json()) as ApiResponse<{ csrfToken: string }>;
      if (json.data?.csrfToken) {
        inMemoryCsrfToken = json.data.csrfToken;
      }
    }
  } catch {
    // Let the caller handle network unavailability cleanly
  }
  return inMemoryCsrfToken;
}

export async function apiRequest<T>(
  path: string,
  options: { method?: string; body?: unknown; skipCsrf?: boolean } = {}
): Promise<T> {
  const method = (options.method || 'GET').toUpperCase();
  const headers: Record<string, string> = { Accept: 'application/json' };

  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  if (!options.skipCsrf && ['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) {
    const csrf = await ensureCsrfToken();
    if (csrf) headers['X-CSRF-Token'] = csrf;
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method,
      headers,
      credentials: 'include',
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });
  } catch {
    throw new ApiError(
      0,
      'Unable to reach the Next Horizon Java Servlet API (/api). Ensure Apache Tomcat 9 and Oracle AI Database 26ai Free are running.',
      null,
      true
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') || '';
  if (!contentType.includes('application/json')) {
    throw new ApiError(
      response.status,
      'The Java Servlet API (/api) is not running on this host. Deploy the Maven WAR to Apache Tomcat 9 connected to Oracle AI Database 26ai Free.',
      null,
      true
    );
  }

  let payload: ApiResponse<T>;
  try {
    payload = (await response.json()) as ApiResponse<T>;
  } catch {
    throw new ApiError(response.status, 'Received an unreadable JSON response from the server.');
  }

  if (!response.ok || !payload.success) {
    throw new ApiError(response.status, payload.message || `Request failed (${response.status}).`, payload.errors ?? null);
  }

  return payload.data as T;
}
