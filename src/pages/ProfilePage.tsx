import { useEffect, useState, type FormEvent } from 'react';
import { WorkspaceLayout } from '../components/AppShell';
import { ErrorBanner, LoadingState } from '../components/StateViews';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiRequest, ApiError } from '../services/api';
import type { JobRole, UserProfile } from '../types/api';

export function ProfilePage() {
  const { refreshUser } = useAuth();
  const { notify } = useToast();
  const [roles, setRoles] = useState<JobRole[]>([]);
  const [form, setForm] = useState({
    fullName: '', phone: '', location: '', qualification: '', collegeUniversity: '',
    graduationYear: '', bio: '', avatarUrl: '', githubUrl: '', linkedinUrl: '', portfolioUrl: '', targetRoleId: '',
  });
  const [email, setEmail] = useState('');
  const [roleName, setRoleName] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true); setError(null);
    try {
      const [profile, roleList] = await Promise.all([
        apiRequest<UserProfile>('/profile'),
        apiRequest<JobRole[]>('/roles'),
      ]);
      setEmail(profile.email);
      setRoleName(profile.role);
      setRoles(roleList);
      setForm({
        fullName: profile.fullName || '',
        phone: profile.phone || '',
        location: profile.location || '',
        qualification: profile.qualification || '',
        collegeUniversity: profile.collegeUniversity || '',
        graduationYear: profile.graduationYear ? String(profile.graduationYear) : '',
        bio: profile.bio || '',
        avatarUrl: profile.avatarUrl || '',
        githubUrl: profile.githubUrl || '',
        linkedinUrl: profile.linkedinUrl || '',
        portfolioUrl: profile.portfolioUrl || '',
        targetRoleId: profile.targetRoleId ? String(profile.targetRoleId) : '',
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load profile.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setSaving(true); setFieldErrors({}); setError(null);
    try {
      await apiRequest('/profile', {
        method: 'PUT',
        body: {
          ...form,
          graduationYear: form.graduationYear ? Number(form.graduationYear) : null,
          targetRoleId: form.targetRoleId ? Number(form.targetRoleId) : null,
        },
      });
      await refreshUser();
      notify('Profile and academic details saved.', 'success');
    } catch (err) {
      if (err instanceof ApiError && err.errors && typeof err.errors === 'object') {
        setFieldErrors(err.errors);
      }
      setError(err instanceof Error ? err.message : 'Failed to save profile.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <WorkspaceLayout title="Profile & Academic Information" breadcrumb="Module 2 · Account">
      {loading && <LoadingState rows={6} label="Loading profile..." />}
      {!loading && error && <div className="mb-3"><ErrorBanner message={error} onRetry={load} /></div>}
      {!loading && (
        <form onSubmit={handleSubmit} className="nh-surface p-4">
          <div className="nh-meta mb-4 pb-3 nh-hairline-b">
            <span>{email}</span>
            <span className="nh-meta-sep">·</span>
            <span>Role: {roleName}</span>
          </div>
          <div className="row g-3">
            <div className="col-md-6">
              <label className="form-label" htmlFor="p-name">Full name</label>
              <input id="p-name" className={`form-control ${fieldErrors.fullName ? 'is-invalid' : ''}`} value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} required />
              {fieldErrors.fullName && <div className="invalid-feedback">{fieldErrors.fullName}</div>}
            </div>
            <div className="col-md-6">
              <label className="form-label" htmlFor="p-phone">Phone / Contact</label>
              <input id="p-phone" className={`form-control ${fieldErrors.phone ? 'is-invalid' : ''}`} value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} />
              {fieldErrors.phone && <div className="invalid-feedback">{fieldErrors.phone}</div>}
            </div>
            <div className="col-md-6">
              <label className="form-label" htmlFor="p-qual">Academic Qualification</label>
              <input id="p-qual" className="form-control" placeholder="e.g. B.Tech Computer Science" value={form.qualification} onChange={(e) => setForm({ ...form, qualification: e.target.value })} />
            </div>
            <div className="col-md-4">
              <label className="form-label" htmlFor="p-uni">College / University</label>
              <input id="p-uni" className="form-control" value={form.collegeUniversity} onChange={(e) => setForm({ ...form, collegeUniversity: e.target.value })} />
            </div>
            <div className="col-md-2">
              <label className="form-label" htmlFor="p-yr">Grad Year</label>
              <input id="p-yr" type="number" className={`form-control nh-num ${fieldErrors.graduationYear ? 'is-invalid' : ''}`} value={form.graduationYear} onChange={(e) => setForm({ ...form, graduationYear: e.target.value })} />
              {fieldErrors.graduationYear && <div className="invalid-feedback">{fieldErrors.graduationYear}</div>}
            </div>
            <div className="col-md-6">
              <label className="form-label" htmlFor="p-loc">Location</label>
              <input id="p-loc" className="form-control" value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} />
            </div>
            <div className="col-md-6">
              <label className="form-label" htmlFor="p-role">Target Job Role</label>
              <select id="p-role" className="form-select" value={form.targetRoleId} onChange={(e) => setForm({ ...form, targetRoleId: e.target.value })}>
                <option value="">Select target role...</option>
                {roles.map((r) => <option key={r.roleId} value={r.roleId}>{r.name} (v{r.currentVersion})</option>)}
              </select>
            </div>
            <div className="col-md-4">
              <label className="form-label" htmlFor="p-gh">GitHub URL</label>
              <input id="p-gh" className={`form-control ${fieldErrors.githubUrl ? 'is-invalid' : ''}`} placeholder="https://github.com/..." value={form.githubUrl} onChange={(e) => setForm({ ...form, githubUrl: e.target.value })} />
              {fieldErrors.githubUrl && <div className="invalid-feedback">{fieldErrors.githubUrl}</div>}
            </div>
            <div className="col-md-4">
              <label className="form-label" htmlFor="p-li">LinkedIn URL</label>
              <input id="p-li" className={`form-control ${fieldErrors.linkedinUrl ? 'is-invalid' : ''}`} placeholder="https://linkedin.com/in/..." value={form.linkedinUrl} onChange={(e) => setForm({ ...form, linkedinUrl: e.target.value })} />
            </div>
            <div className="col-md-4">
              <label className="form-label" htmlFor="p-av">Avatar Image URL</label>
              <input id="p-av" className={`form-control ${fieldErrors.avatarUrl ? 'is-invalid' : ''}`} placeholder="https://..." value={form.avatarUrl} onChange={(e) => setForm({ ...form, avatarUrl: e.target.value })} />
            </div>
            <div className="col-12">
              <label className="form-label" htmlFor="p-bio">Short Bio</label>
              <textarea id="p-bio" rows={3} className="form-control" value={form.bio} onChange={(e) => setForm({ ...form, bio: e.target.value })} />
            </div>
          </div>
          <div className="mt-4 d-flex justify-content-end">
            <button type="submit" className="btn btn-primary px-4" disabled={saving}>
              {saving ? 'Saving...' : 'Save Profile'}
            </button>
          </div>
        </form>
      )}
    </WorkspaceLayout>
  );
}
