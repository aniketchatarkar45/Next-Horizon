import { useState, type FormEvent, type ReactNode } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { BrandLogo } from '../components/BrandLogo';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiRequest, ApiError } from '../services/api';

function AuthSplitShell({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  return (
    <div className="nh-auth-wrap">
      <div className="nh-auth-media">
        <img
          src={`${import.meta.env.BASE_URL}src/assets/images/auth_editorial_architecture_1798289269033.jpg`}
          alt="Warm sunlit architectural staircase opening toward a clear horizon"
          referrerPolicy="no-referrer"
        />
        <div className="nh-auth-scrim" />
        <div className="position-relative">
          <Link to="/" className="text-decoration-none">
            <BrandLogo variant="dark" size={30} />
          </Link>
        </div>
        <div className="position-relative" style={{ maxWidth: 440 }}>
          <h2 className="h2 mb-3" style={{ color: '#FAF6F0' }}>
            Discover Your Skills, Overcome Your Gaps, and Build a Better Future.
          </h2>
          <p className="mb-0" style={{ color: 'rgba(250,246,240,0.82)', fontSize: '0.94rem' }}>
            Backed directly by Java 25 Servlets, Apache Tomcat 9, JDBC PreparedStatements, and Oracle AI Database 26ai Free.
          </p>
        </div>
      </div>

      <div className="d-flex flex-column justify-content-center align-items-center p-4 p-md-5" style={{ backgroundColor: 'var(--nh-ivory)' }}>
        <div className="w-100" style={{ maxWidth: 420 }}>
          <div className="d-lg-none mb-4">
            <Link to="/" className="text-decoration-none">
              <BrandLogo variant="light" size={28} />
            </Link>
          </div>
          <h1 className="h2 mb-1">{title}</h1>
          <p className="text-muted small mb-4">{subtitle}</p>
          {children}
        </div>
      </div>
    </div>
  );
}

export function LoginPage() {
  const { login, adminBootstrapAvailable } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const from = (location.state as { from?: string } | null)?.from || '/dashboard';

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!email.trim() || !password) {
      setError('Enter both your email address and password.');
      return;
    }
    setSubmitting(true);
    try {
      const user = await login(email.trim(), password);
      notify(`Welcome back, ${user.fullName}.`, 'success');
      navigate(user.role === 'ADMIN' && from === '/dashboard' ? '/admin' : from, { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to sign in.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthSplitShell title="Sign in to Next Horizon" subtitle="Access your assessments, skill gaps, roadmaps, and job tracker.">
      {error && <div className="alert alert-danger py-2 small" role="alert">{error}</div>}
      <form onSubmit={handleSubmit} className="d-flex flex-column gap-3" noValidate>
        <div>
          <label htmlFor="login-email" className="form-label">Email address</label>
          <input id="login-email" type="email" className="form-control" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" required />
        </div>
        <div>
          <div className="d-flex justify-content-between align-items-center">
            <label htmlFor="login-pass" className="form-label">Password</label>
            <Link to="/forgot-password" className="small text-decoration-none">Forgot password?</Link>
          </div>
          <input id="login-pass" type="password" className="form-control" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" required />
        </div>
        <button type="submit" className="btn btn-primary py-2" disabled={submitting}>
          {submitting ? 'Signing in...' : 'Sign In'}
        </button>
      </form>
      <div className="mt-4 small text-muted d-flex flex-column gap-1">
        <div>New to Next Horizon? <Link to="/register" className="fw-medium text-decoration-none">Create an account</Link></div>
        {adminBootstrapAvailable && (
          <div>First deployment? <Link to="/setup-admin" className="fw-medium text-decoration-none">Initialize first administrator</Link></div>
        )}
      </div>
    </AuthSplitShell>
  );
}

export function RegisterPage() {
  const { register } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFieldErrors({});
    if (password !== confirmPassword) {
      setFieldErrors({ confirmPassword: 'Passwords do not match.' });
      return;
    }
    setSubmitting(true);
    try {
      await register(fullName.trim(), email.trim(), password, confirmPassword);
      notify('Account created with standard USER access.', 'success');
      navigate('/profile', { replace: true });
    } catch (err) {
      if (err instanceof ApiError && err.errors && typeof err.errors === 'object') {
        setFieldErrors(err.errors);
      }
      setError(err instanceof Error ? err.message : 'Registration failed.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthSplitShell title="Create your account" subtitle="Public registration creates a learner account (USER role only).">
      {error && <div className="alert alert-danger py-2 small" role="alert">{error}</div>}
      <form onSubmit={handleSubmit} className="d-flex flex-column gap-3" noValidate>
        <div>
          <label htmlFor="reg-name" className="form-label">Full name</label>
          <input id="reg-name" type="text" className={`form-control ${fieldErrors.fullName ? 'is-invalid' : ''}`} value={fullName} onChange={(e) => setFullName(e.target.value)} required />
          {fieldErrors.fullName && <div className="invalid-feedback">{fieldErrors.fullName}</div>}
        </div>
        <div>
          <label htmlFor="reg-email" className="form-label">Email address</label>
          <input id="reg-email" type="email" className={`form-control ${fieldErrors.email ? 'is-invalid' : ''}`} value={email} onChange={(e) => setEmail(e.target.value)} required />
          {fieldErrors.email && <div className="invalid-feedback">{fieldErrors.email}</div>}
        </div>
        <div>
          <label htmlFor="reg-pass" className="form-label">Password</label>
          <input id="reg-pass" type="password" className={`form-control ${fieldErrors.password ? 'is-invalid' : ''}`} value={password} onChange={(e) => setPassword(e.target.value)} required />
          <div className="form-text">Min 8 chars with uppercase, lowercase, number, and symbol.</div>
          {fieldErrors.password && <div className="invalid-feedback">{fieldErrors.password}</div>}
        </div>
        <div>
          <label htmlFor="reg-confirm" className="form-label">Confirm password</label>
          <input id="reg-confirm" type="password" className={`form-control ${fieldErrors.confirmPassword ? 'is-invalid' : ''}`} value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} required />
          {fieldErrors.confirmPassword && <div className="invalid-feedback">{fieldErrors.confirmPassword}</div>}
        </div>
        <button type="submit" className="btn btn-primary py-2" disabled={submitting}>
          {submitting ? 'Creating account...' : 'Create Account'}
        </button>
      </form>
      <div className="mt-4 small text-muted">
        Already have an account? <Link to="/login" className="fw-medium text-decoration-none">Sign in</Link>
      </div>
    </AuthSplitShell>
  );
}

export function ForgotPasswordPage() {
  const [searchParams] = useSearchParams();
  const initialToken = searchParams.get('token') || '';
  const [mode, setMode] = useState<'forgot' | 'reset'>(initialToken ? 'reset' : 'forgot');
  const [email, setEmail] = useState('');
  const [token, setToken] = useState(initialToken);
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const submitForgot = async (e: FormEvent) => {
    e.preventDefault();
    setError(null); setMessage(null); setSubmitting(true);
    try {
      const data = await apiRequest<{ message: string }>('/auth/forgot-password', {
        method: 'POST', body: { email }, skipCsrf: true,
      });
      setMessage(data.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Request failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const submitReset = async (e: FormEvent) => {
    e.preventDefault();
    setError(null); setMessage(null); setSubmitting(true);
    try {
      await apiRequest('/auth/reset-password', {
        method: 'POST', body: { token, newPassword, confirmPassword }, skipCsrf: true,
      });
      setMessage('Password updated successfully. You may now sign in.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Reset failed.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthSplitShell title="Password recovery" subtitle="Request a time-limited reset token or apply an existing token.">
      <div className="nh-segmented mb-4">
        <button type="button" className={mode === 'forgot' ? 'active' : ''} onClick={() => setMode('forgot')}>Request Reset</button>
        <button type="button" className={mode === 'reset' ? 'active' : ''} onClick={() => setMode('reset')}>Apply Token</button>
      </div>
      {message && <div className="alert alert-success py-2 small">{message}</div>}
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {mode === 'forgot' ? (
        <form onSubmit={submitForgot} className="d-flex flex-column gap-3">
          <div>
            <label htmlFor="fp-email" className="form-label">Account email</label>
            <input id="fp-email" type="email" className="form-control" value={email} onChange={(e) => setEmail(e.target.value)} required />
          </div>
          <button type="submit" className="btn btn-primary" disabled={submitting}>{submitting ? 'Sending...' : 'Request Reset Token'}</button>
        </form>
      ) : (
        <form onSubmit={submitReset} className="d-flex flex-column gap-3">
          <div>
            <label htmlFor="rp-token" className="form-label">Reset token</label>
            <input id="rp-token" type="text" className="form-control nh-mono" value={token} onChange={(e) => setToken(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="rp-pass" className="form-label">New password</label>
            <input id="rp-pass" type="password" className="form-control" value={newPassword} onChange={(e) => setNewPassword(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="rp-conf" className="form-label">Confirm password</label>
            <input id="rp-conf" type="password" className="form-control" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} required />
          </div>
          <button type="submit" className="btn btn-primary" disabled={submitting}>{submitting ? 'Updating...' : 'Update Password'}</button>
        </form>
      )}
      <div className="mt-4 small"><Link to="/login" className="text-decoration-none">Back to Sign In</Link></div>
    </AuthSplitShell>
  );
}

export function BootstrapAdminPage() {
  const { adminBootstrapAvailable, backendOffline, bootstrapAdmin } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [setupToken, setSetupToken] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null); setSubmitting(true);
    try {
      await bootstrapAdmin(fullName.trim(), email.trim(), password, confirmPassword, setupToken.trim());
      notify('First ADMIN account initialized. Bootstrap is now permanently locked.', 'success');
      navigate('/admin', { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Bootstrap failed.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthSplitShell title="First-run admin setup" subtitle="One-time initialization protected by admin.bootstrap.token in external db.properties.">
      {backendOffline && (
        <div className="alert alert-warning small">
          Java Servlet backend is offline. Start Apache Tomcat 9 and Oracle AI Database 26ai Free to run first-admin initialization.
        </div>
      )}
      {adminBootstrapAvailable === false ? (
        <div className="nh-surface p-4">
          <div className="nh-status nh-status-success mb-2">Setup Locked</div>
          <p className="small text-muted mb-3">An administrator account has already been initialized in Oracle. This endpoint is permanently disabled.</p>
          <Link to="/login" className="btn btn-primary btn-sm">Go to Sign In</Link>
        </div>
      ) : (
        <form onSubmit={handleSubmit} className="d-flex flex-column gap-3">
          {error && <div className="alert alert-danger py-2 small">{error}</div>}
          <div>
            <label htmlFor="ba-token" className="form-label">Setup token (from db.properties)</label>
            <input id="ba-token" type="password" className="form-control nh-mono" value={setupToken} onChange={(e) => setSetupToken(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="ba-name" className="form-label">Administrator name</label>
            <input id="ba-name" type="text" className="form-control" value={fullName} onChange={(e) => setFullName(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="ba-email" className="form-label">Administrator email</label>
            <input id="ba-email" type="email" className="form-control" value={email} onChange={(e) => setEmail(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="ba-pass" className="form-label">Password</label>
            <input id="ba-pass" type="password" className="form-control" value={password} onChange={(e) => setPassword(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="ba-conf" className="form-label">Confirm password</label>
            <input id="ba-conf" type="password" className="form-control" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} required />
          </div>
          <button type="submit" className="btn btn-primary py-2" disabled={submitting || backendOffline}>
            {submitting ? 'Initializing...' : 'Initialize First Admin'}
          </button>
        </form>
      )}
      <div className="mt-4 small"><Link to="/" className="text-decoration-none">Return to Home</Link></div>
    </AuthSplitShell>
  );
}
